package com.learningenglish.account;

public record AuthenticationResponse(AccountResponse account, NavigationTarget nextStep) {
}
