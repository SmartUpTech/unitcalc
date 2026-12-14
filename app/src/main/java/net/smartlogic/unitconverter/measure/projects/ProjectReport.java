package net.smartlogic.unitconverter.measure.projects;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import androidx.core.content.ContextCompat;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.PreparedDocumentFiles;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.io.File;
import java.io.IOException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Paper report: project, date, measurements with their tiers, note. Same layout for PDF and PNG. */
public final class ProjectReport {
    static final String DIRECTORY = "measure_exports", PREFIX = "measure-";
    // A4 in PostScript points.
    private static final int WIDTH = 595, HEIGHT = 842, MARGIN = 40, GAP = 10;
    private static final int TITLE = 20, BODY = 12, IMAGE_SCALE = 2;

    private final Context context;
    private final List<StaticLayout> blocks = new ArrayList<>();

    private ProjectReport(Context context, ProjectStore.Project project, List<ProjectStore.Item> items,
            boolean notes, boolean accuracy) {
        this.context = context;
        add(project.name, TITLE, true, false);
        add(context.getString(R.string.export_date, DateFormat.getDateInstance().format(new Date())), BODY, false, true);
        add(context.getString(R.string.project_measurements), BODY, true, false);
        for (ProjectStore.Item item : items) {
            String tool = CalculatorCatalog.titleForId(context, item.toolId);
            String line = tool + " · " + item.label() + "\n" + item.value();
            if (accuracy) {
                line += "\n" + context.getString(R.string.project_item_detail,
                        context.getString(Confidence.label(item.confidence)),
                        DateFormat.getDateInstance().format(new Date(item.createdAt)));
            }
            add(line, BODY, false, false);
        }
        if (notes && project.note != null && !project.note.trim().isEmpty()) {
            add(context.getString(R.string.project_note), BODY, true, false);
            for (String paragraph : project.note.split("\n")) add(paragraph, BODY, false, false);
        }
    }

    private void add(String text, int size, boolean bold, boolean muted) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        paint.setColor(ContextCompat.getColor(context,
                muted ? R.color.measure_report_muted : R.color.measure_report_ink));
        blocks.add(StaticLayout.Builder.obtain(text, 0, text.length(), paint, WIDTH - 2 * MARGIN)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build());
    }

    private void draw(Canvas canvas, StaticLayout block, int y) {
        canvas.save();
        canvas.translate(MARGIN, y);
        block.draw(canvas);
        canvas.restore();
    }

    public static File pdf(Context context, ProjectStore.Project project, List<ProjectStore.Item> items,
            boolean notes, boolean accuracy) throws IOException {
        ProjectReport report = new ProjectReport(context, project, items, notes, accuracy);
        return PreparedDocumentFiles.create(context, DIRECTORY, PREFIX, "pdf", output -> {
            PdfDocument document = new PdfDocument();
            try {
                int number = 0, y = MARGIN;
                PdfDocument.Page page = null;
                for (StaticLayout block : report.blocks) {
                    if (page != null && y + block.getHeight() > HEIGHT - MARGIN) {
                        document.finishPage(page);
                        page = null;
                    }
                    if (page == null) {
                        page = document.startPage(new PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, ++number).create());
                        y = MARGIN;
                    }
                    report.draw(page.getCanvas(), block, y);
                    y += block.getHeight() + GAP;
                }
                if (page != null) document.finishPage(page);
                document.writeTo(output);
            } finally {
                document.close();
            }
        });
    }

    public static File image(Context context, ProjectStore.Project project, List<ProjectStore.Item> items,
            boolean notes, boolean accuracy) throws IOException {
        ProjectReport report = new ProjectReport(context, project, items, notes, accuracy);
        int height = 2 * MARGIN;
        for (StaticLayout block : report.blocks) height += block.getHeight() + GAP;
        // Keeps very large projects inside the bitmap memory budget.
        int capped = Math.min(height, 4 * HEIGHT);
        if (height > capped) throw new IOException("Project is too long for one image; use PDF");
        return PreparedDocumentFiles.create(context, DIRECTORY, PREFIX, "png", output -> {
            Bitmap bitmap = Bitmap.createBitmap(WIDTH * IMAGE_SCALE, capped * IMAGE_SCALE, Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(bitmap);
                canvas.drawColor(ContextCompat.getColor(context, R.color.measure_report_paper));
                canvas.scale(IMAGE_SCALE, IMAGE_SCALE);
                int y = MARGIN;
                for (StaticLayout block : report.blocks) {
                    report.draw(canvas, block, y);
                    y += block.getHeight() + GAP;
                }
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("PNG failed");
            } finally {
                bitmap.recycle();
            }
        });
    }
}
