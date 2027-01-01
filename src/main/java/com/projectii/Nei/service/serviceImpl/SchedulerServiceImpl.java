package com.projectii.Nei.service.serviceImpl;

import com.projectii.Nei.enums.RunStatus;
import com.projectii.Nei.enums.TaskStatus;
import com.projectii.Nei.model.ScheduleRun;
import com.projectii.Nei.model.Task;
import com.projectii.Nei.model.TaskLink;
import com.projectii.Nei.payload.response.RunStateDto;
import com.projectii.Nei.repository.ScheduleRunRepository;
import com.projectii.Nei.repository.TaskLinkRepository;
import com.projectii.Nei.repository.TaskRepository;
import com.projectii.Nei.service.SchedulerService;
import com.projectii.Nei.service.utilityService.TaskReminderEvent;
import com.projectii.Nei.service.utilityService.TaskStartedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SchedulerServiceImpl implements SchedulerService {
    private final ScheduleRunRepository runRepo;
    private final TaskRepository taskRepo;
    private final TaskLinkRepository linkRepo;
    private final ApplicationEventPublisher events;

    // ------------------------------------------------------------------ play / stop / restart

    @Override
    @Transactional
    public RunStateDto play(LocalDate date) {
        runRepo.findByStatus(RunStatus.RUNNING).stream()
                .filter(r -> r.getDate().equals(date))
                .forEach(r -> r.setStatus(RunStatus.STOPPED));          // never two live runs

        Task first = taskRepo.findChainStarts(date).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Thread some tasks first"));

        ScheduleRun run = new ScheduleRun();
        run.setDate(date);
        run.setStatus(RunStatus.RUNNING);
        run.setCurrentTask(first);
        run.setLastReminderAt(Instant.now());
        ScheduleRun saved = runRepo.save(run);

        events.publishEvent(new TaskStartedEvent(saved.getId(), first.getId(), first.getTitle()));
        return toState(saved);
    }

    @Override
    @Transactional
    public RunStateDto stop(UUID runId) {
        ScheduleRun run = runRepo.findById(runId).orElseThrow();
        run.setStatus(RunStatus.STOPPED);
        return toState(run);
    }

    @Override
    @Transactional
    public RunStateDto restart(UUID runId) {
        ScheduleRun old = runRepo.findById(runId).orElseThrow();
        old.setStatus(RunStatus.STOPPED);
        taskRepo.resetStatusByDate(old.getDate(), TaskStatus.PENDING);
        return play(old.getDate());
    }

    // ------------------------------------------------------------------ moving through the chain

    /** The user pressed "Finished, next". */
    @Override
    @Transactional
    public RunStateDto finishCurrent(UUID runId) {
        ScheduleRun run = runRepo.findById(runId).orElseThrow();
        if (run.getStatus() != RunStatus.RUNNING || run.getCurrentTask() == null)
            throw new IllegalStateException("No active task to finish");
        advance(run);
        return toState(run);
    }

    /**
     * Marks the current task done and moves to the next task in its chain.
     * Shared by the button (finishCurrent) and the timer (tick) so both behave the same.
     */
    private void advance(ScheduleRun run) {
        Task done = run.getCurrentTask();
        done.setStatus(TaskStatus.DONE);

        Optional<Task> next = linkRepo.findByFromTask(done).map(TaskLink::getToTask);
        run.setCurrentTask(next.orElse(null));
        run.setLastReminderAt(Instant.now());      // also acts as "when this task became current"

        next.ifPresent(t -> events.publishEvent(
                new TaskStartedEvent(run.getId(), t.getId(), t.getTitle())));

        if (next.isEmpty() && nextChainStart(run.getDate()).isEmpty())
            run.setStatus(RunStatus.COMPLETED);
    }

    // ------------------------------------------------------------------ canvas + state

    @Override
    @Transactional
    public void updatePosition(UUID taskId, double x, double y) {
        Task task = taskRepo.findById(taskId).orElseThrow(() -> new RuntimeException("task was not found"));
        task.setPosX(x);
        task.setPosY(y);
        taskRepo.save(task);
    }

    @Transactional(readOnly = true)
    @Override
    public RunStateDto getState(UUID runId) {
        return toState(runRepo.findById(runId).orElseThrow());
    }

    private RunStateDto toState(ScheduleRun run) {
        Task cur = run.getCurrentTask();
        Task next = (cur == null) ? null
                : linkRepo.findByFromTask(cur).map(TaskLink::getToTask).orElse(null);
        LocalTime waitingUntil = (cur == null && run.getStatus() == RunStatus.RUNNING)
                ? nextChainStart(run.getDate()).map(Task::getStartTime).orElse(null)
                : null;
        return new RunStateDto(run.getId(), run.getStatus(),
                cur == null ? null : cur.getId(), cur == null ? null : cur.getTitle(),
                next == null ? null : next.getId(), next == null ? null : next.getTitle(),
                waitingUntil);
    }

    private Optional<Task> firstOpen(Task t) {
        Optional<Task> cur = Optional.of(t);
        while (cur.isPresent() && cur.get().getStatus() != TaskStatus.PENDING)
            cur = linkRepo.findByFromTask(cur.get()).map(TaskLink::getToTask);
        return cur;
    }

    private Optional<Task> nextChainStart(LocalDate date) {
        return taskRepo.findChainStarts(date).stream()
                .map(this::firstOpen).flatMap(Optional::stream).findFirst();
    }

    // ------------------------------------------------------------------ the timer

    @Scheduled(fixedRate = 60_000)
    @Transactional
    public void tick() {
        Instant now = Instant.now();
        LocalTime nowTime = LocalTime.now();

        for (ScheduleRun run : runRepo.findByStatus(RunStatus.RUNNING)) {

            // 1) between chains: start the next one when its time has come
            if (run.getCurrentTask() == null) {
                nextChainStart(run.getDate())
                        .filter(t -> t.getStartTime() == null || !t.getStartTime().isAfter(nowTime))
                        .ifPresent(t -> {
                            run.setCurrentTask(t);
                            run.setLastReminderAt(now);
                            events.publishEvent(new TaskStartedEvent(run.getId(), t.getId(), t.getTitle()));
                        });
                continue;
            }

            Task cur = run.getCurrentTask();

            // 2) the task's time is up: move on to the next one by itself
            if (timeIsUp(cur, run, nowTime)) {
                advance(run);
                continue;
            }

            // 3) still running: remind every 30 minutes
            if (Duration.between(run.getLastReminderAt(), now).toMinutes() >= 30) {
                events.publishEvent(new TaskReminderEvent(run.getId(), cur.getId(), cur.getTitle()));
                run.setLastReminderAt(now);
            }
        }
    }

    /**
     * True when the task has an end time that has passed AND the task became current before that end time.
     * The second check stops a cascade: if Play is pressed after a task's window already closed
     * (say Play at 16:00 for a 15:10 - 15:25 task), it is NOT auto-finished. It stays current and keeps
     * reminding until the user presses "Finished, next".
     * (lastReminderAt is reset whenever a task becomes current and only moves forward by reminders,
     * which stop once the end time passes, so it works as the "became current" time.)
     */
    private boolean timeIsUp(Task cur, ScheduleRun run, LocalTime nowTime) {
        LocalTime end = cur.getEndTime();
        if (end == null || end.isAfter(nowTime)) return false;
        LocalTime becameCurrent = run.getLastReminderAt()
                .atZone(ZoneId.systemDefault()).toLocalTime();
        return becameCurrent.isBefore(end);
    }
}
