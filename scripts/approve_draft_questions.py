"""Approve admin drafts through the existing API; no direct database updates."""
import argparse
import getpass
import json
import sys
import urllib.error
import urllib.parse
import urllib.request


class Api:
    def __init__(self, base):
        parsed = urllib.parse.urlsplit(base)
        if parsed.scheme != 'https' and not (parsed.scheme == 'http' and parsed.hostname in ('127.0.0.1', 'localhost', '::1')):
            raise ValueError('Use HTTPS, or HTTP on loopback inside the Ubuntu SSH session.')
        self.base = base.rstrip('/')
        self.token = None
        class NoRedirect(urllib.request.HTTPRedirectHandler):
            def redirect_request(self, *args, **kwargs):
                return None
        self.opener = urllib.request.build_opener(NoRedirect())

    def call(self, method, path, body=None):
        headers = {'Accept': 'application/json'}
        if self.token:
            headers['Authorization'] = 'Bearer ' + self.token
        data = None
        if body is not None:
            headers['Content-Type'] = 'application/json'
            data = json.dumps(body).encode('utf-8')
        request = urllib.request.Request(self.base + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=60) as response:
                raw = response.read()
                return json.loads(raw) if raw else None
        except urllib.error.HTTPError as error:
            # Never print request headers, credentials or response bodies.
            raise RuntimeError(f'HTTP {error.code}: {method} {path}') from None
        except urllib.error.URLError:
            raise RuntimeError('Cannot connect to the backend.') from None


def collect(api, statuses):
    result = []
    seen = set()
    # Snapshot all pages BEFORE changing status, otherwise changing results skips rows.
    for status in statuses:
        page = 0
        while True:
            query = urllib.parse.urlencode({'status': status, 'page': page, 'size': 50})
            response = api.call('GET', '/api/admin/questions?' + query)
            items = response['items']
            for item in items:
                if item['id'] not in seen:
                    seen.add(item['id'])
                    result.append(item)
            if not items or (page + 1) * response['size'] >= response['totalElements']:
                break
            page += 1
    return result


def approve(api, drafts):
    completed = 0
    for draft in drafts:
        path = '/api/admin/questions/' + urllib.parse.quote(draft['id'], safe='')
        if draft['status'] == 'DRAFT':
            draft = api.call('POST', path + '/submit', {'version': draft['version'], 'note': 'Operator bulk submission'})
        if draft['status'] != 'PENDING_REVIEW':
            raise RuntimeError('Unexpected state; reload drafts before continuing: ' + draft['id'])
        approved = api.call('POST', path + '/approve', {'version': draft['version'], 'note': 'Operator bulk approval'})
        if approved['status'] != 'APPROVED' or not approved.get('publishedVersionId'):
            raise RuntimeError('Approval did not create a question version: ' + draft['id'])
        completed += 1
        print(f'Approved {completed}/{len(drafts)}: {draft["id"]}', flush=True)
    return completed


def main():
    parser = argparse.ArgumentParser(description='Approve ALL admin draft questions in the connected backend, across skills and levels. Does not publish lessons.')
    parser.add_argument('--base-url', default='http://127.0.0.1:8080')
    parser.add_argument('--email', default='admin@quanlhn.com')
    parser.add_argument('--include-pending', action='store_true', help='Also approve pending-review questions, e.g. after an interrupted run.')
    parser.add_argument('--check', action='store_true', help='Only list the number of eligible questions; no submission/approval.')
    args = parser.parse_args()
    api = Api(args.base_url)
    try:
        login = api.call('POST', '/api/auth/login', {'email': args.email, 'password': getpass.getpass('Admin password: ')})
        api.token = login['accessToken']
        if 'ADMIN' not in login['account']['roles']:
            raise RuntimeError('An ADMIN account is required.')
        statuses = ['DRAFT', 'PENDING_REVIEW'] if args.include_pending else ['DRAFT']
        drafts = collect(api, statuses)
        print(f'Found {len(drafts)} eligible questions across ALL skills/levels.', flush=True)
        if args.check:
            return
        total = approve(api, drafts)
        print(f'Done: {total} approved. Lesson publication is still required for learners.')
    finally:
        if api.token:
            try:
                api.call('POST', '/api/auth/logout')
            except RuntimeError:
                print('Could not revoke this script login token.', file=sys.stderr)


if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, ValueError, KeyError) as error:
        print(str(error), file=sys.stderr)
        print('Stopped. Earlier approvals remain committed. Fix the error and rerun with --include-pending to resume.', file=sys.stderr)
        sys.exit(1)
    except KeyboardInterrupt:
        print('\nStopped; use --include-pending to resume after checking the current state.', file=sys.stderr)
        sys.exit(130)
