package com.projectii.Nei.service.utilityService;

import com.projectii.Nei.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SchedulerNotifications {
    private final DesktopToast toast;
    private final TaskRepository tasks;

    @EventListener
    public void started(TaskStartedEvent e) { show(e.taskId(), "Now: " + e.title()); }

    @EventListener
    public void reminder(TaskReminderEvent e) { show(e.taskId(), "Still not done: " + e.title()); }

    private void show(UUID id, String message) {
        boolean hasAlarm = tasks.findById(id)
                .map(t -> t.getAlarm() != null && t.getAlarm().isActive()).orElse(false);
        if (!hasAlarm) toast.show("Nei", message);   // the alarm already covers it
    }
}