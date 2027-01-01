package com.projectii.Nei.ui.service.impl;

import com.projectii.Nei.enums.TaskCategory;
import com.projectii.Nei.enums.TaskStatus;
import com.projectii.Nei.model.*;
import com.projectii.Nei.repository.TaskLinkRepository;
import com.projectii.Nei.repository.TaskRepository;
import com.projectii.Nei.ui.model.SubItem;
import com.projectii.Nei.ui.model.TaskItem;
import com.projectii.Nei.ui.service.TaskUiService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Real TaskUiService. Replaces the mock (delete the mock once this works).
 *
 * Needs ONE line added to TaskRepository:
 *     List<Task> findByDate(LocalDate date);
 */
@Service
@Primary
@Transactional
@RequiredArgsConstructor
public class TaskUiServiceImpl implements TaskUiService {

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final TaskRepository taskRepo;
    private final TaskLinkRepository linkRepo;

    /**
     * The views compare tasks with == (selected row, active node), so the same task must always come
     * back as the same TaskItem object. We keep one TaskItem per task id and refresh it in place.
     */
    private final Map<String, TaskItem> cache = new ConcurrentHashMap<>();

    // ------------------------------------------------------------------ read

    @Override
    @Transactional(readOnly = true)
    public List<TaskItem> all() {
        List<Task> rows = new ArrayList<>(taskRepo.findByDate(LocalDate.now()));
        rows.sort(Comparator
                .comparing(Task::getStartTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Task::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())));

        Map<UUID, UUID> nextOf = new HashMap<>();
        for (TaskLink l : linkRepo.findAll())
            nextOf.putIfAbsent(l.getFromTask().getId(), l.getToTask().getId());

        Map<String, TaskItem> fresh = new LinkedHashMap<>();
        for (Task t : rows) fresh.put(t.getId().toString(), toItem(t));

        for (Task t : rows) {
            UUID n = nextOf.get(t.getId());
            fresh.get(t.getId().toString()).next = (n == null) ? null : fresh.get(n.toString());
        }
        cache.entrySet().removeIf(e -> !fresh.containsKey(e.getKey()) && e.getValue().note.isBlank());
        return new ArrayList<>(fresh.values());
    }

    // ----------------------------------------------------------------- write

    @Override
    public void add(TaskItem item) {
        Task t = new Task();
        t.setTitle(item.title);
        t.setDescription(item.description);
        t.setDate(item.due != null ? item.due : LocalDate.now());
        t.setStatus(TaskStatus.PENDING);
        t.setCategory(categoryOf(item.list));
        applyRange(t, item.time);
        if (item.x >= 0) { t.setPosX(item.x); t.setPosY(item.y); }

        Task saved = taskRepo.save(t);
        item.id = saved.getId().toString();          // replace the throwaway id
        cache.put(item.id, item);
    }

    @Override
    public void save(TaskItem item) {
        Task t = find(item.id);
        if (t == null) return;

        t.setTitle(item.title);
        t.setDescription(item.description);
        if (item.due != null) t.setDate(item.due);
        t.setCategory(categoryOf(item.list));

        boolean isDone = t.getStatus() == TaskStatus.DONE;
        if (item.done && !isDone) t.setStatus(TaskStatus.DONE);
        else if (!item.done && isDone) t.setStatus(TaskStatus.PENDING);
        else if (t.getStatus() == null) t.setStatus(TaskStatus.PENDING);

        applyRange(t, item.time);
        t.setPosX(item.x < 0 ? null : item.x);
        t.setPosY(item.y < 0 ? null : item.y);

        // only touch the alarm when the minutes changed, so a plain save never resets its timer
        if (!Objects.equals(alarmMinutes(t), item.alarm)) setAlarm(t, item.alarm);

        t.getSubTasks().clear();                      // orphanRemoval deletes the old rows
        for (SubItem s : item.subs) t.addSubTask(fromSub(s));

        String text = item.note == null ? "" : item.note;
        if (t.getNotes() != null) {
            t.getNotes().setNote(text);
        } else if (!text.isBlank()) {
            Notes n = new Notes();
            n.setNote(text);
            t.setNotes(n);
        }

        taskRepo.save(t);
    }

    @Override
    public void delete(TaskItem item) {
        Task t = find(item.id);
        if (t == null) return;
        linkRepo.deleteAll(linksTouching(t.getId()));   // clear threads in and out first
        taskRepo.delete(t);
        cache.remove(item.id);
    }

    @Override
    public void move(String taskId, double x, double y) {
        Task t = find(taskId);
        if (t == null) return;
        t.setPosX(x);
        t.setPosY(y);
        taskRepo.save(t);
    }

    // ----------------------------------------------------------------- links

    @Override
    public boolean link(String fromId, String toId) {
        if (fromId.equals(toId)) return false;
        Task from = find(fromId), to = find(toId);
        if (from == null || to == null) return false;

        List<TaskLink> links = linkRepo.findAll();

        // already threaded this way: nothing to do
        for (TaskLink l : links)
            if (l.getFromTask().getId().equals(from.getId()) && l.getToTask().getId().equals(to.getId()))
                return true;

        // loop check: walking forward from "to" must never reach "from"
        Map<UUID, UUID> nextOf = new HashMap<>();
        for (TaskLink l : links) nextOf.putIfAbsent(l.getFromTask().getId(), l.getToTask().getId());
        Set<UUID> seen = new HashSet<>();
        for (UUID cur = to.getId(); cur != null && seen.add(cur); cur = nextOf.get(cur))
            if (cur.equals(from.getId())) return false;

        // keep chains straight: one thread out of "from", one thread into "to"
        List<TaskLink> replace = links.stream()
                .filter(l -> l.getFromTask().getId().equals(from.getId())
                        || l.getToTask().getId().equals(to.getId()))
                .collect(Collectors.toList());
        linkRepo.deleteAll(replace);

        TaskLink nl = new TaskLink();
        nl.setFromTask(from);
        nl.setToTask(to);
        linkRepo.save(nl);
        return true;
    }

    @Override
    public void unlink(String fromId, String toId) {
        UUID f = UUID.fromString(fromId), t = UUID.fromString(toId);
        List<TaskLink> hit = linkRepo.findAll().stream()
                .filter(l -> l.getFromTask().getId().equals(f) && l.getToTask().getId().equals(t))
                .collect(Collectors.toList());
        linkRepo.deleteAll(hit);
    }

    // --------------------------------------------------------------- mapping

    private TaskItem toItem(Task t) {
        String id = t.getId().toString();
        TaskItem it = cache.get(id);
        if (it == null) {
            it = new TaskItem(t.getTitle(), listOf(t), t.getDate(), t.getStatus() == TaskStatus.DONE);
            it.id = id;
            cache.put(id, it);
        }
        it.title = t.getTitle();
        it.description = nz(t.getDescription());
        it.list = listOf(t);
        it.due = t.getDate();
        it.done = t.getStatus() == TaskStatus.DONE;
        it.time = rangeText(t);
        it.x = t.getPosX() == null ? -1 : t.getPosX();
        it.y = t.getPosY() == null ? -1 : t.getPosY();
        it.note = noteText(t);
        it.alarm = alarmMinutes(t);
        it.subs.clear();
        for (SubTasks s : t.getSubTasks()) it.subs.add(toSub(s));
        return it;
    }

    private static String listOf(Task t) {
        return t.getCategory() == TaskCategory.WORK ? "Work" : "Personal";
    }

    private static TaskCategory categoryOf(String list) {
        return "Work".equals(list) ? TaskCategory.WORK : TaskCategory.PERSONAL;
    }

    private static String rangeText(Task t) {
        LocalTime s = t.getStartTime(), e = t.getEndTime();
        if (s == null) return "";
        return e == null ? HHMM.format(s) : HHMM.format(s) + " - " + HHMM.format(e);
    }

    /** "09:00 - 10:00" -> startTime + endTime (the scheduler's tick() needs endTime). */
    private static void applyRange(Task t, String range) {
        t.setStartTime(null);
        t.setEndTime(null);
        if (range == null || range.isBlank()) return;
        try {
            String[] p = range.split("-");
            t.setStartTime(LocalTime.parse(p[0].trim()));
            if (p.length > 1 && !p[1].isBlank()) t.setEndTime(LocalTime.parse(p[1].trim()));
        } catch (Exception ignored) { /* free text from the old field: leave times empty */ }
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private Task find(String id) {
        try {
            return taskRepo.findById(UUID.fromString(id)).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;                                // throwaway id that never reached the DB
        }
    }

    private List<TaskLink> linksTouching(UUID taskId) {
        return linkRepo.findAll().stream()
                .filter(l -> l.getFromTask().getId().equals(taskId) || l.getToTask().getId().equals(taskId))
                .collect(Collectors.toList());
    }

    // ============ ADJUST THESE to your real entity field names (I haven't seen them) ============

    /** Notes entity: assumed a text field called "content". */
    private String noteText(Task t) {
        return t.getNotes() == null ? "" : nz(t.getNotes().getNote());
    }

    /** Alarm entity: assumed Alarm.intervalMinutes (Integer). */
    private Integer alarmMinutes(Task t) {
        return t.getAlarm() == null ? null : t.getAlarm().getIntervalMinutes();
    }

    private void setAlarm(Task t, Integer minutes) {
        if (minutes == null) { t.setAlarm(null); return; }   // orphanRemoval deletes it

        // same rules as TaskService.createAlarmReminder
        LocalDate date = t.getDate() != null ? t.getDate() : LocalDate.now();
        LocalTime from = t.getStartTime() != null ? t.getStartTime() : LocalTime.now();
        LocalTime to = t.getEndTime() != null ? t.getEndTime() : LocalTime.MAX;
        LocalDateTime startAt = date.atTime(from);
        LocalDateTime stopAt = date.atTime(to);

        if (!stopAt.isAfter(startAt))
            throw new IllegalStateException("The alarm end must be after its start");
        if (!stopAt.isAfter(LocalDateTime.now()))
            throw new IllegalStateException("This task's time has already passed, so an alarm can't fire");

        Alarm a = new Alarm();
        a.setIntervalMinutes(minutes);
        a.setStartAt(startAt);
        a.setStopAt(stopAt);
        a.setNextFireAt(startAt);   // first reminder at the start time
        a.setActive(true);          // this was the missing piece: it stayed false before
        t.setAlarm(a);
        t.setRecurring(true);
    }

    /** SubTasks entity: assumed "title" and boolean "done". */
    private SubItem toSub(SubTasks s) {
        return new SubItem(s.getNameOfSubTask(), s.isDone());
    }

    private SubTasks fromSub(SubItem s) {
        SubTasks st = new SubTasks();
        st.setNameOfSubTask(s.title);
        st.setDone(s.done);
        return st;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskItem> withNotes() {
        return taskRepo.findByNotesIsNotNull().stream()
                .map(this::toItem)
                .filter(t -> !t.note.isBlank())
                .toList();
    }
}