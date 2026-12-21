package com.projectii.Nei.ui.today;

import com.projectii.Nei.ui.app.MainLayout;
import com.projectii.Nei.ui.model.SubItem;
import com.projectii.Nei.ui.model.TaskItem;
import com.projectii.Nei.ui.service.SettingsUiService;
import com.projectii.Nei.ui.service.TaskUiService;
import com.projectii.Nei.ui.shared.NeiView;
import com.projectii.Nei.ui.shared.TaskDialogs;
import com.projectii.Nei.ui.shared.TimeRangeField;
import com.projectii.Nei.ui.shared.UiState;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Today, as a small quiet card: the date, what is scheduled, what is left to do.
 * Click a task to edit it (the editor takes over the card), Save or the back arrow returns to the list.
 */
@CssImport("./styles/today.css")     // still needed: the task editor's styles live here
@CssImport("./styles/compact.css")
@Route(value = "today", layout = MainLayout.class)
@PageTitle("Today | Nei")
public class TodayView extends NeiView {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final TaskUiService tasks;
    private final SettingsUiService settings;
    private final UiState state;
    private boolean editing = false;     // true = the editor is showing instead of the list
    private boolean focusAdd = false;    // put the cursor back in "Add a task" after adding one

    public TodayView(TaskUiService tasks, SettingsUiService settings, UiState state) {
        this.tasks = tasks;
        this.settings = settings;
        this.state = state;
        refresh();
    }

    @Override
    protected void refresh() {
        removeAll();
        add(editing && state.selected != null ? buildEditorCard() : buildListCard());
    }

    private void alarmDialog(TaskItem t) {
        TaskDialogs.openAlarm(t, tasks, settings, this::refresh);
    }

    // ---------------- the list card ----------------

    private Component buildListCard() {
        Div card = new Div();
        card.addClassName("nei-c");
        card.add(buildHeader(), buildBody(), buildAddRow());
        return card;
    }

    private Component buildHeader() {
        LocalDate today = LocalDate.now();
        Span day = new Span(today.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)));
        day.addClassName("nei-c-day");
        Span date = new Span(today.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH)));
        date.addClassName("nei-c-date");
        Div title = new Div(day, date);
        title.addClassName("nei-c-title");

        // the "..." button filters by list
        Button more = new Button(new Icon(VaadinIcon.ELLIPSIS_DOTS_H));
        more.addClassName("nei-c-more");
        more.getElement().setAttribute("title", "Show: All / Personal / Work");
        more.getElement().setAttribute("aria-label", "Filter tasks");
        ContextMenu menu = new ContextMenu(more);
        menu.setOpenOnClick(true);
        menu.addItem(filterLabel("All", null), e -> setFilter(null));
        menu.addItem(filterLabel("Personal", "Personal"), e -> setFilter("Personal"));
        menu.addItem(filterLabel("Work", "Work"), e -> setFilter("Work"));

        Div head = new Div(title, more);
        head.addClassName("nei-c-head");
        return head;
    }

    private String filterLabel(String label, String list) {
        boolean on = (list == null && state.listFilter == null) || (list != null && list.equals(state.listFilter));
        return (on ? "\u2713  " : "     ") + label;
    }

    private void setFilter(String list) {
        state.listFilter = list;
        refresh();
    }

    private Component buildBody() {
        Div body = new Div();
        body.addClassName("nei-c-body");

        List<TaskItem> open = tasks.all().stream()
                .filter(t -> !t.done)
                .filter(t -> state.listFilter == null || state.listFilter.equals(t.list))
                .toList();
        List<TaskItem> scheduled = open.stream()
                .filter(t -> startOf(t.time) != null)
                .sorted(Comparator.comparing((TaskItem t) -> startOf(t.time)))
                .toList();
        List<TaskItem> plain = open.stream()
                .filter(t -> startOf(t.time) == null)
                .toList();

        if (open.isEmpty()) {
            Div empty = new Div(new Span("Nothing planned for today."));
            empty.addClassName("nei-c-empty");
            body.add(empty);
            return body;
        }

        if (!scheduled.isEmpty()) {
            body.add(section(scheduled.size() + " scheduled", scheduled, true));
        }
        if (!plain.isEmpty()) {
            body.add(section(plain.size() + (plain.size() == 1 ? " task" : " tasks"), plain, false));
        }

        int limit = settings.account().maxTasksPerDay;
        if (open.size() > limit) {
            Div warn = new Div(new Span("Over your daily limit of " + limit + ". Consider moving one to tomorrow."));
            warn.addClassName("nei-c-warn");
            body.add(warn);
        }
        return body;
    }

    private Component section(String strong, List<TaskItem> rows, boolean timed) {
        Span a = new Span("You have ");
        Span b = new Span(strong);
        b.addClassName("nei-c-strong");
        Span c = new Span(" today");
        Div line = new Div(a, b, c);
        line.addClassName("nei-c-line");

        Div list = new Div();
        list.addClassName("nei-c-list");
        rows.forEach(t -> list.add(taskRow(t, timed)));

        Div sec = new Div(line, list);
        sec.addClassName("nei-c-sec");
        return sec;
    }

    private Component taskRow(TaskItem t, boolean timed) {
        // the circle: finish the task
        Div check = new Div();
        check.addClassName("nei-c-check");
        check.getElement().setAttribute("role", "checkbox");
        check.getElement().setAttribute("aria-checked", "false");
        check.getElement().setAttribute("title", "Mark as done");
        check.addClickListener(e -> {
            t.done = true;
            tasks.save(t);
            refresh();
        });

        // the text: open the editor
        Div text = new Div();
        text.addClassName("nei-c-text");
        Span name = new Span(t.title);
        text.add(name);
        LocalTime start = startOf(t.time);
        if (timed && start != null) {
            Span at = new Span(" at ");
            at.addClassName("nei-c-at");
            Span time = new Span(start.format(CLOCK));
            time.addClassName("nei-c-time");
            text.add(at, time);
        }
        text.addClickListener(e -> {
            state.selected = t;
            editing = true;
            refresh();
        });

        Div row = new Div(check, text);
        row.addClassName("nei-c-row");

        if (t.due != null && !t.due.equals(LocalDate.now())) {
            Span when = new Span(t.due.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)));
            when.addClassName("nei-c-meta");
            row.add(when);
        }
        Span dot = new Span();
        dot.addClassName("nei-c-dot");
        dot.addClassName("Work".equals(t.list) ? "is-work" : "is-personal");
        dot.getElement().setAttribute("title", t.list);
        row.add(dot);
        return row;
    }

    private Component buildAddRow() {
        TextField add = new TextField();
        add.addClassName("nei-add");
        add.setPlaceholder("Add a task");
        add.setPrefixComponent(new Icon(VaadinIcon.PLUS));
        add.setWidthFull();
        add.setValueChangeMode(ValueChangeMode.EAGER);   // so Enter always sees what was typed
        add.getElement()
                .addEventListener("keydown", ev -> addTask(add))
                .setFilter("event.key === 'Enter'");

        Div row = new Div(add);
        row.addClassName("nei-c-add");
        if (focusAdd) {
            focusAdd = false;
            add.focus();
        }
        return row;
    }

    private void addTask(TextField field) {
        String value = field.getValue();
        if (value == null || value.isBlank()) return;
        String list = state.listFilter == null ? "Personal" : state.listFilter;
        tasks.add(new TaskItem(value.trim(), list, LocalDate.now(), false));
        focusAdd = true;
        refresh();
    }

    /** "09:00 - 10:00" -> 09:00, or null when the task has no time. */
    private LocalTime startOf(String range) {
        if (range == null || range.isBlank()) return null;
        try {
            return LocalTime.parse(range.trim().split("[\\s-]+")[0]);
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------- the editor card ----------------

    private Component buildEditorCard() {
        Button back = new Button("Today", new Icon(VaadinIcon.ANGLE_LEFT));
        back.addClassName("nei-c-back");
        back.addClickListener(e -> {
            editing = false;
            refresh();
        });
        Div head = new Div(back);
        head.addClassName("nei-c-head");

        Div editor = new Div(detEditor(state.selected));
        editor.addClassName("nei-c-editor");

        Div card = new Div(head, editor);
        card.addClassName("nei-c");
        return card;
    }

    // ---------------- task editor (unchanged from the old Today page) ----------------

    private Component detEditor(TaskItem t) {
        Div wrap = new Div();
        wrap.addClassName("nei-det-editor");

        TextField title = new TextField();
        title.setValue(t.title);
        title.setWidthFull();
        title.addClassName("nei-det-title");

        TextArea desc = new TextArea();
        desc.setPlaceholder("Description");
        desc.setValue(t.description);
        desc.setWidthFull();
        desc.setMinHeight("90px");
        desc.addClassName("nei-det-desc");

        Select<String> list = new Select<>();
        list.setItems("Personal", "Work");
        list.setValue(t.list);

        DatePicker due = new DatePicker();
        due.setValue(t.due);

        // start/end pickers + duration chips (reads/writes the same "09:00 - 10:00" string)
        TimeRangeField time = new TimeRangeField();
        time.setValue(t.time == null ? "" : t.time);
        time.setNextStartSupplier(() -> nextFreeStart(t, due.getValue()));

        Div tags = new Div(tag("Tag 1", "tag-a"), tag("+ Add tag", "tag-c"));
        tags.addClassName("nei-tags");

        // ---- subtasks ----
        Div addSub = new Div(new Icon(VaadinIcon.PLUS), new Span("Add subtask"));
        addSub.addClassName("nei-det-addsub");

        Div subs = new Div();
        subs.addClassName("nei-subs");
        for (SubItem s : t.subs) {
            subs.add(subRow(t, s));
        }

        TextField subInput = new TextField();
        subInput.setPlaceholder("Subtask title, press Enter");
        subInput.setWidthFull();
        subInput.addClassName("nei-sub-input");
        subInput.setVisible(false);

        addSub.addClickListener(e -> {
            subInput.setVisible(true);
            subInput.focus();
        });

        subInput.addKeyDownListener(Key.ENTER, e -> {
            String v = subInput.getValue() == null ? "" : subInput.getValue().trim();
            if (v.isEmpty()) return;

            SubItem s = new SubItem(v,false);   // adjust to your SubItem constructor
            t.subs.add(s);
            tasks.save(t);

            subs.add(subRow(t, s));      // append directly, no refresh() (keeps unsaved edits)

            subInput.clear();
            subInput.focus();
        });
        subInput.addKeyDownListener(Key.ESCAPE, e -> {
            subInput.clear();
            subInput.setVisible(false);
        });

        String note = t.note == null ? "" : t.note;

        Button noteBtn = new Button();
        noteBtn.setText(note.isBlank() ? "Open Notes" : "Open in Notes");
        noteBtn.setIcon(new Icon(VaadinIcon.NOTEBOOK));
        noteBtn.addClassName("nei-btn-ghost");
        noteBtn.addClickListener(e -> {
            state.selected = t;
            go("notes");
        });

        Div noteSec = new Div(noteBtn);
        if (!note.isBlank()) {
            Div n = new Div(note);
            n.addClassName("nei-note");
            noteSec.add(n);
        }

        Button alarmBtn = new Button();
        alarmBtn.setText(t.alarm == null ? "Set reminder" : "Reminder: every " + t.alarm + "m");
        alarmBtn.setIcon(new Icon(VaadinIcon.BELL));
        alarmBtn.addClassName("nei-btn-ghost");
        alarmBtn.addClickListener(e -> alarmDialog(t));

        Button del = new Button();
        del.setText("Delete");
        del.addClassName("nei-btn-ghost");
        del.addClickListener(e -> {
            if (state.running == t) state.running = null;
            tasks.delete(t);
            state.selected = null;
            editing = false;
            refresh();
        });

        Button save = new Button();
        save.setText("Save changes");
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.addClassName("nei-btn-primary");
        save.addClickListener(e -> {
            if (time.isInvalid()) {
                Notification.show("Fix the time range first");
                return;
            }
            t.title = title.getValue();
            t.description = desc.getValue();
            if (list.getValue() != null) t.list = list.getValue();
            t.due = due.getValue();
            t.time = time.getValue();
            tasks.save(t);
            Notification.show("Saved");
            editing = false;
            refresh();
        });

        Div actions = new Div(del, save);
        actions.addClassName("nei-actions");

        wrap.add(
                sec("Title", title),
                sec("Description", desc),
                sec("When", propRow("Time", time), propRow("Due date", due)),
                sec("Where", propRow("List", list), tagsBlock("Tags", tags)),
                sec("Subtasks", addSub, subInput, subs),
                sec("Note", noteSec),
                sec("Reminder", alarmBtn),
                actions);
        return wrap;
    }

    /** Start for a new task: end of the last task on that date; never in the past; 09:00 if nothing else. */
    private LocalTime nextFreeStart(TaskItem current, LocalDate day) {
        LocalDate d = day == null ? LocalDate.now() : day;
        LocalTime latest = null;
        for (TaskItem x : tasks.all()) {
            if (x == current || x.done || x.due == null || !x.due.equals(d)) continue;
            LocalTime end = endOf(x.time);
            if (end != null && (latest == null || end.isAfter(latest))) latest = end;
        }
        if (d.equals(LocalDate.now())) {
            LocalTime now = LocalTime.now().withSecond(0).withNano(0);
            now = now.plusMinutes((5 - now.getMinute() % 5) % 5);
            if (latest == null || now.isAfter(latest)) return now;
        }
        return latest != null ? latest : LocalTime.of(9, 0);
    }

    private LocalTime endOf(String range) {
        if (range == null || !range.contains("-")) return null;
        try {
            return LocalTime.parse(range.split("-")[1].trim());
        } catch (Exception e) {
            return null;
        }
    }

    /** One subtask row; toggling the checkbox saves immediately. */
    private Component subRow(TaskItem t, SubItem s) {
        Div row = new Div();
        row.addClassName("nei-sub-row");
        Checkbox cb = new Checkbox();
        cb.setValue(s.done);
        cb.addValueChangeListener(e -> {
            s.done = e.getValue();
            tasks.save(t);
        });
        row.add(cb, new Span(s.title));
        return row;
    }

    private Component sec(String label, Component... body) {
        Div s = new Div();
        s.addClassName("nei-det-sec");
        Span l = new Span(label);
        l.addClassName("nei-det-label");
        s.add(l);
        for (Component c : body) s.add(c);
        return s;
    }

    private Component tagsBlock(String label, Div tags) {
        Div w = new Div();
        w.addClassName("nei-prop");
        Span l = new Span(label);
        w.add(l, tags);
        return w;
    }

    private Component propRow(String label, Component c) {
        Div r = new Div(new Span(label), c);
        r.addClassName("nei-prop");
        return r;
    }

    private int openCount(String list) {
        return (int) tasks.all().stream()
                .filter(x -> !x.done && (list == null || x.list.equals(list)))
                .count();
    }

    private Span tag(String t, String cls) {
        Span s = new Span(t);
        s.addClassName("nei-tag");
        s.addClassName(cls);
        return s;
    }
}