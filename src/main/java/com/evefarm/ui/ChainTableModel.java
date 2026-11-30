package com.evefarm.ui;

import com.evefarm.service.BuildPlanner;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.util.Text;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class ChainTableModel extends ColumnTableModel<ChainTableModel.Line> {

    public record Input(int typeId, String name, long quantity, String source) {
    }

    public record Job(String step, int typeId, String item, String madeBy, int runs, long makes, long needed,
                      long inStock, long surplus, Duration time, List<Input> inputs) {

        String uses() {
            return inputs.stream().map(input -> String.format(Locale.US, "%,d %s", input.quantity(), input.name()))
                    .collect(Collectors.joining(", "));
        }
    }

    public record Line(Job job, Input input) {

        public boolean isJob() {
            return input == null;
        }
    }

    private static final List<ColumnDef<Line>> COLUMNS = List.of(
            new ColumnDef<>("step", "Step", String.class, l -> l.isJob() ? l.job().step() : "",
                    "The step and how long it takes. The jobs of one step run side by side; run the steps in order. "
                            + "Click the arrow, or double-click a row, to see what the job uses"),
            new ColumnDef<>("item", "Item", String.class, l -> l.isJob() ? l.job().item() : l.input().name(),
                    "What the job makes, and under it what the job uses"),
            new ColumnDef<>("madeBy", "Made by", String.class,
                    l -> l.isJob() ? l.job().madeBy() : l.input().source(),
                    "Whether a reaction or a manufacturing job makes it. For what a job uses: the step that makes "
                            + "it, Bought for the Shopping list, or In stock"),
            new ColumnDef<>("runs", "Runs", String.class, job(j -> j.runs() > 0 ? Text.count(j.runs()) : ""),
                    "How many runs the job needs"),
            new ColumnDef<>("makes", "Makes", String.class, job(j -> Text.count(j.makes())),
                    "How many units the job makes"),
            new ColumnDef<>("needed", "Needed", String.class,
                    l -> Text.count(l.isJob() ? l.job().needed() : l.input().quantity()),
                    "How many units the chain needs. For what a job uses: how many the job uses"),
            new ColumnDef<>("inStock", "In Stock", String.class,
                    job(j -> j.inStock() > 0 ? Text.count(j.inStock()) : ""),
                    "How many come from your assets (see the Stock setting)"),
            new ColumnDef<>("surplus", "Surplus", String.class,
                    job(j -> j.surplus() > 0 ? Text.count(j.surplus()) : ""),
                    "What the job makes beyond what the chain needs"),
            new ColumnDef<>("time", "Job Time", String.class, job(j -> PlanTableModel.formatDuration(j.time())),
                    "How long the job takes"),
            new ColumnDef<>("usesList", "Uses", String.class, false, job(Job::uses),
                    "The materials the job uses, on one line"),
            new ColumnDef<>("typeId", "Type ID", Integer.class, false,
                    l -> l.isJob() ? l.job().typeId() : l.input().typeId(),
                    "EVE's ID of the item type")
    );

    private final Set<Integer> expanded = new HashSet<>();
    private List<Job> jobs = List.of();

    public ChainTableModel() {
        super(COLUMNS);
    }

    private static Function<Line, Object> job(Function<Job, Object> value) {
        return line -> line.isJob() ? value.apply(line.job()) : "";
    }

    static String source(Integer step, BuildPlanner.Purchase purchase, BuildPlanner.Component component) {
        if (step != null) {
            return "Step " + step;
        }
        if (purchase != null) {
            return purchase.toBuy() > 0 ? "Bought" : "In stock";
        }
        return component != null && component.fromStock() > 0 ? "In stock" : "Bought";
    }

    public void setJobs(List<Job> jobs) {
        this.jobs = jobs;
        refresh();
    }

    public boolean isExpanded(Job job) {
        return expanded.contains(job.typeId());
    }

    public void setExpanded(Job job, boolean open) {
        if (open) {
            expanded.add(job.typeId());
        } else {
            expanded.remove(job.typeId());
        }
        refresh();
    }

    public void setAllExpanded(boolean open) {
        expanded.clear();
        if (open) {
            jobs.forEach(job -> expanded.add(job.typeId()));
        }
        refresh();
    }

    public int rowOf(Job job) {
        return rows().indexOf(new Line(job, null));
    }

    private void refresh() {
        List<Line> lines = new ArrayList<>();
        for (Job job : jobs) {
            lines.add(new Line(job, null));
            if (isExpanded(job)) {
                job.inputs().forEach(input -> lines.add(new Line(job, input)));
            }
        }
        setRows(lines);
    }
}
