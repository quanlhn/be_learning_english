package com.learningenglish.authoring;

import java.util.*;
import java.util.function.Function;
import com.learningenglish.account.AccountService;
import com.learningenglish.authoring.AuthoringDtos.*;
import com.learningenglish.learning.LearningProblem;
import com.learningenglish.shared.error.ResourceNotFoundException;
import org.springframework.stereotype.Service;

/** Reviews many items in one request. Each item commits on its own, so one bad item never blocks the rest. */
@Service
public class BulkReviewService {
    private final AuthoringService service;
    private final AccountService accounts;
    public BulkReviewService(AuthoringService service,AccountService accounts) { this.service=service;this.accounts=accounts; }

    public BulkResult approveQuestions(UUID actor,List<UUID> ids) {
        return each(actor,ids,id->service.question(actor,id).content().title(),id->{
            var draft=service.question(actor,id);
            switch(draft.status()) {
                case APPROVED -> { return "ALREADY_APPROVED"; }
                // A reviewer asked for changes; approving it again in bulk would hide that request.
                case REJECTED -> { return "NEEDS_CHANGES"; }
                default -> { }
            }
            if(draft.status()==Status.DRAFT) { draft=service.submit(actor,id,new Review(draft.version(),null)); }
            service.approve(actor,id,new Review(draft.version(),"Bulk approval"));
            return null;
        });
    }
    public BulkResult publishLessons(UUID actor,List<UUID> ids) {
        return each(actor,ids,id->service.lesson(actor,id).content().title(),id->{
            var lesson=service.lesson(actor,id);
            if(lesson.status().equals("PUBLISHED")) { return "ALREADY_APPROVED"; }
            service.publishLesson(actor,id,new Review(lesson.version(),"Bulk publication"));
            return null;
        });
    }
    private BulkResult each(UUID actor,List<UUID> ids,Function<UUID,String> title,Function<UUID,String> review) {
        accounts.requireAdmin(actor);var items=new ArrayList<BulkItem>();
        for(UUID id:new LinkedHashSet<>(ids)) {
            String name=null,code;
            try { name=title.apply(id);code=review.apply(id); }
            catch(ResourceNotFoundException missing) { code="NOT_FOUND"; }
            catch(LearningProblem problem) { code=problem.getCode(); }
            items.add(new BulkItem(id,name,code==null,code));
        }
        int succeeded=(int)items.stream().filter(BulkItem::success).count();
        return new BulkResult(succeeded,items.size()-succeeded,items);
    }
}
