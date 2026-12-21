package com.projectii.Nei.service.serviceImpl;

import com.projectii.Nei.payload.utitityRecords.AlarmNotification;
import com.projectii.Nei.service.utilityService.DesktopToast;
import com.projectii.Nei.service.utilityService.NotificationSender;

import com.vaadin.flow.shared.Registration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

@Component
@Slf4j
@RequiredArgsConstructor
public class AlarmBroadcaster implements NotificationSender {
    private final Set<Consumer<AlarmNotification>> listeners = ConcurrentHashMap.newKeySet();
    private final DesktopToast toast;

    public Registration register(Consumer<AlarmNotification> l) { listeners.add(l); return () -> listeners.remove(l); }

    public void send(AlarmNotification n) {
        log.info("ALARM: {}", n.message());
        toast.show("Nei", n.message());          // Windows notification bar
        listeners.forEach(l -> l.accept(n));
    }
}
