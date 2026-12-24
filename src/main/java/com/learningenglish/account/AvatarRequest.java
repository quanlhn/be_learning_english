package com.learningenglish.account;

import jakarta.validation.constraints.NotNull;

public record AvatarRequest(@NotNull AvatarKey avatar) {
}
