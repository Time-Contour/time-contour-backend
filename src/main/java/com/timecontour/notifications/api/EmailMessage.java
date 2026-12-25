package com.timecontour.notifications.api;

/** Plain-text mail. Do not log message bodies: they can contain verification codes. */
public record EmailMessage(String recipient, String subject, String body) {

    @Override
    public String toString() {
        return "EmailMessage[content=redacted]";
    }
}
