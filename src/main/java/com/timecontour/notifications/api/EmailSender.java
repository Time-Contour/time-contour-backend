package com.timecontour.notifications.api;

/** Future delivery adapter contract. No implementation is registered until a mail provider is configured. */
public interface EmailSender {

    void send(EmailMessage message);
}
