package com.timecontour.notifications.internal.application;

import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.notifications.internal.persistence.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.UUID;
import java.time.Clock;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
class Delivery {
    private final NotificationRepository notifications;
    private final ProjectAccess access;
    private final Clock clock;

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void send(UUID event,UUID project,UUID user,String message,String kind) {
        if (!access.participant(project,user)) return;
        var id=UUID.nameUUIDFromBytes((event+":"+user+":"+kind).getBytes(StandardCharsets.UTF_8));
        notifications.deliver(id,user,message,kind,clock.instant());
    }
}
