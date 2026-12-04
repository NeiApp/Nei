package com.projectii.Nei.ui.shared;

import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.timepicker.TimePicker;

import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class TimeRangeField extends CustomField<String> {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm");

    private final TimePicker start = new TimePicker();
    private final TimePicker end = new TimePicker();
    private final Span summary = new Span();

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
                // default start = now, rounded up to the next 5 min
                LocalTime now = LocalTime.now().withSecond(0).withNano(0);
                start.setValue(now.plusMinutes(5 - (now.getMinute() % 5)));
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
