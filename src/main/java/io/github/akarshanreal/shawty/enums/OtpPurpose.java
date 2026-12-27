package io.github.akarshanreal.shawty.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OtpPurpose {
    PASSWORD_RESET("password_reset", EmailReason.PASSWORD_RESET_OTP),
    ACCOUNT_DELETE("account_delete", EmailReason.DELETE_ACCOUNT_OTP);

    private final String keySegment;
    private final EmailReason emailReason;
}
