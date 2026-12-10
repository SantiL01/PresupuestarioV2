package com.example.presupuestariov2.utils;

import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.data.modelos.BudgetItem;
import com.example.presupuestariov2.data.modelos.Client;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// Genera el PDF de un presupuesto con PdfDocument (API nativa, sin librerías) y lo guarda en Descargas
public final class PdfExporter {

    private static final String TAG = "Utils_Pdf";
    private static final String FOLDER = "Presupuestario";

    // Hoja A4 en puntos (1/72 pulgada)
    private static final int PAGE_W = 595;
    private static final int PAGE_H = 842;
    private static final int MARGIN = 40;
    private static final int BOTTOM_LIMIT = PAGE_H - 70;

    // Columnas de la tabla de ítems
    private static final int COL_DESC = MARGIN;
    private static final int COL_DESC_W = 240;
    private static final int COL_CANT = 330;
    private static final int COL_UNIT = 385;
    private static final int COL_PRICE_END = 480;
    private static final int COL_SUB_END = PAGE_W - MARGIN;

    // El PDF siempre se imprime en claro, por eso no usa la paleta (que cambia con el modo oscuro)
    private static final int COLOR_PRIMARY = Color.rgb(59, 109, 246);
    private static final int COLOR_TEXT = Color.rgb(27, 29, 40);
    private static final int COLOR_MUTED = Color.rgb(138, 141, 153);
    private static final int COLOR_LINE = Color.rgb(228, 230, 237);
    private static final int COLOR_ROW = Color.rgb(245, 246, 250);

    private PdfExporter() {}

    /**
     * Genera y guarda el PDF. Debe llamarse desde un hilo secundario.
     * @param issuerName nombre de quien emite el presupuesto (usuario en sesión), puede ser null
     * @return Uri del archivo listo para abrir o compartir
     */
    public static Uri export(Context context, Budget budget, Client client, String issuerName) throws IOException {
        PdfDocument doc = new PdfDocument();
        try {
            draw(doc, budget, client, issuerName);
            Uri uri = save(context.getApplicationContext(), doc, fileName(budget));
            Log.i(TAG, "export ok " + uri);
            return uri;
        } finally {
            doc.close();
        }
    }

    // Texto de la carpeta donde se guardó el PDF según la versión de Android
    public static String locationLabel() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? "Descargas/" + FOLDER
                : "la carpeta de la app";
    }

    // Diálogo común tras exportar: abrir o compartir el archivo
    public static void showExportedDialog(Context context, Uri uri) {
        if (context == null || uri == null) return;
        new AlertDialog.Builder(context)
                .setTitle("PDF exportado")
                .setMessage("El presupuesto se guardó en " + locationLabel() + ".")
                .setPositiveButton("Abrir", (d, w) -> open(context, uri))
                .setNeutralButton("Compartir", (d, w) -> share(context, uri))
                .setNegativeButton("Cerrar", null)
                .show();
    }

    // Abre el PDF con una app del teléfono (Intent)
    public static void open(Context context, Uri uri) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/pdf");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "No hay una app para abrir PDF. Probá con Compartir.", Toast.LENGTH_LONG).show();
        }
    }

    // Comparte el PDF con otra app (Intent de compartir)
    public static void share(Context context, Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, "Compartir presupuesto"));
    }

    // ===== Dibujo =====

    // Dibuja todo el presupuesto en el Canvas de la página
    private static void draw(PdfDocument doc, Budget budget, Client client, String issuerName) {
        Paint title = paint(20, COLOR_TEXT, true);
        Paint subtitle = paint(11, COLOR_MUTED, false);
        Paint label = paint(9, COLOR_MUTED, true);
        Paint text = paint(11, COLOR_TEXT, false);
        Paint bold = paint(11, COLOR_TEXT, true);
        Paint primary = paint(11, COLOR_PRIMARY, true);
        Paint fill = new Paint();

        int pageNumber = 1;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create());
        Canvas c = page.getCanvas();

        // Encabezado
        fill.setColor(COLOR_PRIMARY);
        c.drawRect(0, 0, PAGE_W, 8, fill);
        float y = 56;
        String issuer = issuerName != null && !issuerName.trim().isEmpty() ? issuerName.trim() : "Presupuestario";
        c.drawText(issuer, MARGIN, y, title);
        drawRight(c, "PRESUPUESTO", COL_SUB_END, y - 4, primary);
        y += 18;
        c.drawText("Presupuesto generado con Presupuestario", MARGIN, y, subtitle);
        String code = budget.getId() != null && !budget.getId().isEmpty() ? budget.getId() : "Borrador";
        drawRight(c, code, COL_SUB_END, y, bold);
        y += 16;
        drawRight(c, "Fecha: " + budgetDate(budget), COL_SUB_END, y, subtitle);
        y += 24;
        line(c, y);

        // Cliente
        y += 22;
        c.drawText("CLIENTE", MARGIN, y, label);
        y += 16;
        String clientName = client != null ? client.getName() : budget.getClientName();
        c.drawText(clientName != null ? clientName : "-", MARGIN, y, bold);
        if (client != null) {
            if (!client.getEmail().isEmpty()) {
                y += 15;
                c.drawText(client.getEmail(), MARGIN, y, text);
            }
            if (!client.getPhone().isEmpty()) {
                y += 15;
                c.drawText(client.getPhone(), MARGIN, y, text);
            }
        }

        // Descripción del servicio
        if (budget.getDescripcionServicio() != null && !budget.getDescripcionServicio().trim().isEmpty()) {
            y += 26;
            c.drawText("DESCRIPCIÓN DEL SERVICIO", MARGIN, y, label);
            for (String l : wrap(budget.getDescripcionServicio().trim(), text, COL_SUB_END - MARGIN)) {
                y += 15;
                c.drawText(l, MARGIN, y, text);
            }
        }

        // Tabla de ítems
        y += 30;
        y = drawTableHeader(c, y, label, fill);
        List<BudgetItem> items = budget.getItems();
        for (int i = 0; i < items.size(); i++) {
            BudgetItem it = items.get(i);
            List<String> descLines = wrap(it.getDescripcion() != null ? it.getDescripcion() : "", text, COL_DESC_W);
            float rowHeight = Math.max(1, descLines.size()) * 14 + 10;
            if (y + rowHeight > BOTTOM_LIMIT) {
                drawFooter(c, pageNumber, subtitle);
                doc.finishPage(page);
                pageNumber++;
                page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create());
                c = page.getCanvas();
                y = drawTableHeader(c, MARGIN + 10, label, fill);
            }
            if (i % 2 == 1) {
                fill.setColor(COLOR_ROW);
                c.drawRect(MARGIN, y, COL_SUB_END, y + rowHeight, fill);
            }
            float textY = y + 16;
            for (int l = 0; l < descLines.size(); l++) {
                c.drawText(descLines.get(l), COL_DESC + 6, textY + l * 14, text);
            }
            c.drawText(number(it.getCantidad()), COL_CANT, textY, text);
            c.drawText(it.getUnidadMedida() != null ? it.getUnidadMedida() : "", COL_UNIT, textY, text);
            drawRight(c, FormatUtils.money(it.getPrecioUnitario()), COL_PRICE_END, textY, text);
            drawRight(c, FormatUtils.money(it.getSubtotal()), COL_SUB_END - 6, textY, bold);
            y += rowHeight;
        }

        // Total
        if (y + 50 > BOTTOM_LIMIT) {
            drawFooter(c, pageNumber, subtitle);
            doc.finishPage(page);
            pageNumber++;
            page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create());
            c = page.getCanvas();
            y = MARGIN;
        }
        line(c, y + 6);
        y += 30;
        Paint totalLabel = paint(13, COLOR_TEXT, true);
        Paint totalValue = paint(15, COLOR_PRIMARY, true);
        // El monto va alineado a la derecha y la etiqueta justo a su izquierda, así nunca se encimen
        String totalText = FormatUtils.money(budget.getTotalAmount());
        float totalStart = COL_SUB_END - 6 - totalValue.measureText(totalText);
        c.drawText(totalText, totalStart, y, totalValue);
        drawRight(c, "TOTAL", totalStart - 12, y, totalLabel);

        drawFooter(c, pageNumber, subtitle);
        doc.finishPage(page);
    }

    // Dibuja el encabezado de la tabla de ítems
    private static float drawTableHeader(Canvas c, float y, Paint label, Paint fill) {
        fill.setColor(COLOR_LINE);
        c.drawRect(MARGIN, y, COL_SUB_END, y + 22, fill);
        float textY = y + 15;
        c.drawText("DESCRIPCIÓN", COL_DESC + 6, textY, label);
        c.drawText("CANT.", COL_CANT, textY, label);
        c.drawText("UNIDAD", COL_UNIT, textY, label);
        drawRight(c, "P. UNITARIO", COL_PRICE_END, textY, label);
        drawRight(c, "SUBTOTAL", COL_SUB_END - 6, textY, label);
        return y + 22;
    }

    // Dibuja el pie de página con el número de página
    private static void drawFooter(Canvas c, int pageNumber, Paint paint) {
        String generated = "Generado el " + new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());
        c.drawText(generated, MARGIN, PAGE_H - 30, paint);
        drawRight(c, "Página " + pageNumber, COL_SUB_END, PAGE_H - 30, paint);
    }

    private static void line(Canvas c, float y) {
        Paint p = new Paint();
        p.setColor(COLOR_LINE);
        p.setStrokeWidth(1);
        c.drawLine(MARGIN, y, COL_SUB_END, y, p);
    }

    private static void drawRight(Canvas c, String s, float rightX, float y, Paint p) {
        c.drawText(s, rightX - p.measureText(s), y, p);
    }

    private static Paint paint(float size, int color, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
        return p;
    }

    // Corta el texto en líneas que entren en el ancho indicado
    private static List<String> wrap(String text, Paint paint, float maxWidth) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = current.length() == 0 ? word : current + " " + word;
                if (paint.measureText(candidate) <= maxWidth) {
                    current = new StringBuilder(candidate);
                } else {
                    if (current.length() > 0) lines.add(current.toString());
                    // Palabra más larga que el ancho: se corta a la fuerza
                    while (paint.measureText(word) > maxWidth) {
                        int n = paint.breakText(word, true, maxWidth, null);
                        lines.add(word.substring(0, n));
                        word = word.substring(n);
                    }
                    current = new StringBuilder(word);
                }
            }
            lines.add(current.toString());
        }
        return lines;
    }

    private static String number(double value) {
        return value == Math.floor(value)
                ? String.valueOf((long) value)
                : String.format(Locale.getDefault(), "%.2f", value);
    }

    private static String budgetDate(Budget budget) {
        String d = budget.getDate();
        return d == null || d.isEmpty() || "Hoy".equals(d)
                ? FormatUtils.dateText(System.currentTimeMillis()) : d;
    }

    private static String fileName(Budget budget) {
        String code = budget.getId() != null && !budget.getId().isEmpty()
                ? budget.getId().replaceAll("[^A-Za-z0-9]", "")
                : "borrador_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return "Presupuesto_" + code + ".pdf";
    }

    // ===== Guardado =====

    // Guarda el archivo en Descargas según la versión de Android
    private static Uri save(Context context, PdfDocument doc, String fileName) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+: carpeta pública Descargas, sin pedir permisos
            ContentResolver resolver = context.getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("No se pudo crear el archivo en Descargas");
            try (OutputStream os = resolver.openOutputStream(uri)) {
                if (os == null) throw new IOException("No se pudo escribir el archivo");
                doc.writeTo(os);
            } catch (IOException e) {
                resolver.delete(uri, null, null);
                throw e;
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            return uri;
        }
        // Android 7-9: carpeta Descargas propia de la app (no requiere permisos) servida con FileProvider
        File dir = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FOLDER);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("No se pudo crear la carpeta");
        File file = new File(dir, fileName);
        try (FileOutputStream os = new FileOutputStream(file)) {
            doc.writeTo(os);
        }
        return FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
    }
}
