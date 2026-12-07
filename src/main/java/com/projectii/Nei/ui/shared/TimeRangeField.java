package com.projectii.Nei.ui.shared;

// Keep your own package line at the top (same package as TodayView's other UI classes).

import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.timepicker.TimePicker;

import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class TimeRangeField extends CustomField<String> {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm");

    private final TimePicker start = new TimePicker();
    private final TimePicker end = new TimePicker();
    private final Span summary = new Span();

    /** Gives the start time for a new task (the end of the previous task). Set from TodayView. */
    private Supplier<LocalTime> nextStart = () -> null;

    public void setNextStartSupplier(Supplier<LocalTime> s) {
        this.nextStart = s;
    }

    public TimeRangeField() {
        addClassName("nei-timerange");

        start.setPlaceholder("Start");
        end.setPlaceholder("End");
        for (TimePicker p : List.of(start, end)) {
            p.setStep(Duration.ofMinutes(5));
            p.setLocale(Locale.UK);          // 24h display
            p.setClearButtonVisible(true);
            p.setWidthFull();
            p.addValueChangeListener(e -> onChanged());
        }

        summary.addClassName("nei-tr-summary");

        Div pickers = new Div(start, new Span("→"), end, summary);
        pickers.addClassName("nei-tr-pickers");

        Div chips = new Div();
        chips.addClassName("nei-tr-chips");
        chips.add(chip("15m", 15), chip("30m", 30), chip("45m", 45),
                chip("1h", 60), chip("2h", 120));

        add(pickers, chips);
    }

    private Span chip(String label, int minutes) {
        Span c = new Span(label);
        c.addClassName("nei-tr-chip");
        c.addClickListener(e -> {
            if (start.getValue() == null) {
                // start = end of the previous task; if there is none, now rounded up to 5 min
                LocalTime s = nextStart.get();
                if (s == null) {
                    LocalTime now = LocalTime.now().withSecond(0).withNano(0);
                    s = now.plusMinutes((5 - now.getMinute() % 5) % 5);
                }
                start.setValue(s);
            }
            end.setValue(start.getValue().plusMinutes(minutes));
        });
        return c;
    }

    private void onChanged() {
        LocalTime s = start.getValue(), e = end.getValue();
        boolean bad = s != null && e != null && !e.isAfter(s);
        setInvalid(bad);
        setErrorMessage("End must be after start");

        if (s != null && e != null && !bad) {
            long m = Duration.between(s, e).toMinutes();
            summary.setText(m >= 60 ? (m / 60) + "h" + (m % 60 > 0 ? " " + (m % 60) + "m" : "") : m + "m");
        } else {
            summary.setText("");
        }
        updateValue();
    }

    @Override
    protected String generateModelValue() {
        if (start.getValue() == null || end.getValue() == null) return "";
        return F.format(start.getValue()) + " - " + F.format(end.getValue());
    }

    @Override
    protected void setPresentationValue(String v) {
        start.clear();
        end.clear();
        if (v == null || !v.contains("-")) return;
        try {
            String[] p = v.split("-");
            start.setValue(LocalTime.parse(p[0].trim()));
            end.setValue(LocalTime.parse(p[1].trim()));
        } catch (Exception ignored) { /* old free-text value, leave empty */ }
    }
}