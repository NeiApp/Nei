package com.projectii.Nei.ui.review;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

import com.projectii.Nei.ui.model.*;
import com.projectii.Nei.ui.service.*;
import com.projectii.Nei.ui.shared.*;
import com.projectii.Nei.ui.app.MainLayout;

/** Review page: header with Week / Month switch, four stats, then progress and chart cards. */
@CssImport("./styles/components.css")
@CssImport("./styles/review.css")
@Route(value = "review", layout = MainLayout.class)
@PageTitle("Review | Nei")
public class ReviewView extends NeiView {
    private final ReviewUiService reviews;
    private String reviewMode = "week"; // week | month

    public ReviewView(ReviewUiService reviews) {
        this.reviews = reviews;
        refresh();
    }

    @Override
    protected void refresh() {
        removeAll();
        boolean week = reviewMode.equals("week");
        ReviewData r = reviews.review(week);

        Div main = box("rv-grid", summaryCard(r), chartCard(r, week));
        Div notes = box("rv-grid",
                noteCard("What went well", r.wins(), "good"),
                noteCard("Worth watching", r.watch(), "warn"));
        add(box("nei-rv", header(r, week), stats(r), main, notes));
    }

    private Component header(ReviewData r, boolean week) {
        Div titles = box("rv-titles", new H1(r.title()), text("rv-muted", r.range()));
        Div tabs = box("rv-tabs", tab("Week", "week", week), tab("Month", "month", !week));
        return box("rv-head", titles, tabs);
    }

    private Component tab(String label, String mode, boolean on) {
        NativeButton b = new NativeButton(label, e -> {
            reviewMode = mode;
            refresh();
        });
        b.addClassName("rv-tab");
        if (on) b.addClassName("on");
        return b;
    }

    private Component stats(ReviewData r) {
        String streak = r.streak() == 1 ? "1 day" : r.streak() + " days";
        return box("rv-stats",
                stat("Done", String.valueOf(r.done())),
                stat("Skipped", String.valueOf(r.skipped())),
                stat("Streak", streak),
                stat("Best day", String.valueOf(r.best())));
    }

    private Component stat(String label, String value) {
        return box("rv-card", text("rv-muted", label), text("rv-value", value));
    }

    private Component summaryCard(ReviewData r) {
        int pct = r.total() == 0 ? 0 : r.done() * 100 / r.total();
        Div fill = box("rv-fill");
        fill.getStyle().set("width", pct + "%");

        return box("rv-card",
                text("rv-big", pct + "%"),
                text("rv-muted", r.done() + " of " + r.total() + " planned tasks done"),
                box("rv-track", fill),
                text("rv-read", r.summary()),
                text("rv-label", "Try next"),
                text("rv-try", r.tryNext()));
    }

    private Component chartCard(ReviewData r, boolean week) {
        int[] counts = r.counts();
        String[] labels = r.labels();
        int max = 1;
        for (int c : counts) max = Math.max(max, c);

        Div bars = box("rv-bars");
        for (int i = 0; i < counts.length; i++) {
            Div bar = box("rv-bar");
            bar.getStyle().set("height", (counts[i] * 100 / max) + "%");
            Div col = box("rv-col",
                    text("rv-count", String.valueOf(counts[i])),
                    box("rv-well", bar),
                    text("rv-muted", i < labels.length ? labels[i] : ""));
            if (counts[i] == max) col.addClassName("top");
            bars.add(col);
        }
        String title = week ? "Tasks finished per day" : "Tasks finished per week";
        return box("rv-card", text("rv-label", title), bars);
    }

    private Component noteCard(String label, List<String> items, String tone) {
        Div card = box("rv-card", text("rv-label", label));
        if (items == null || items.isEmpty()) {
            card.add(text("rv-muted", "Nothing to note this period."));
        } else {
            for (String item : items) {
                Div row = text("rv-note", item);
                row.addClassName(tone);
                card.add(row);
            }
        }
        return card;
    }

    private static Div box(String cls, Component... children) {
        Div d = new Div(children);
        d.addClassName(cls);
        return d;
    }

    private static Div text(String cls, String value) {
        Div d = box(cls, new Span(value));
        return d;
    }
}