package com.fashionstudiox;

import android.app.Activity;
import android.os.Bundle;
import android.os.Environment;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.graphics.RectF;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQUEST_IMPORT_IMAGE = 7101;
    private DrawingView drawing;
    private int selectedColor = Color.BLACK;
    private boolean eraser = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        getWindow().setStatusBarColor(Color.rgb(25, 25, 30));
        getWindow().setNavigationBarColor(Color.rgb(25, 25, 30));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(12, 10, 12, 8);
        header.setBackgroundColor(Color.rgb(25, 25, 30));

        android.widget.TextView title = new android.widget.TextView(this);
        title.setText("FASHION STUDIO X");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(4, 4, 4, 10);
        header.addView(title);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);

        addTool(tools, "قلم", v -> {
            eraser = false;
            drawing.setTool(selectedColor, false);
        });

        addTool(tools, "ممحاة", v -> {
            eraser = true;
            drawing.setTool(Color.WHITE, true);
        });

        addTool(tools, "أسود", v -> setColor(Color.BLACK));
        addTool(tools, "أحمر", v -> setColor(Color.RED));
        addTool(tools, "أزرق", v -> setColor(Color.BLUE));
        addTool(tools, "أخضر", v -> setColor(Color.rgb(0, 140, 70)));

        addTool(tools, "تراجع", v -> drawing.undo());
        addTool(tools, "مسح", v -> {
            drawing.clear();
            Toast.makeText(this, "تم مسح اللوحة", Toast.LENGTH_SHORT).show();
        });

        addTool(tools, "حفظ PNG", v -> saveDrawing());
        addTool(tools, "استيراد صورة", v -> importImage());

        scroll.addView(tools);
        header.addView(scroll);
        root.addView(header);

        drawing = new DrawingView(this);
        root.addView(drawing,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        android.widget.TextView footer = new android.widget.TextView(this);
        footer.setText("ارسم بالقلم أو بإصبعك  •  FASHION STUDIO X 0.1");
        footer.setTextColor(Color.DKGRAY);
        footer.setTextSize(11);
        footer.setGravity(android.view.Gravity.CENTER);
        footer.setPadding(5, 9, 5, 9);
        root.addView(footer);

        setContentView(root);
    }


    private void importImage() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_IMPORT_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT_IMAGE ||
                resultCode != RESULT_OK || data == null ||
                data.getData() == null) return;

        try {
            android.net.Uri uri = data.getData();
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Bitmap image = decodeImportedImage(uri);
            if (image == null) throw new Exception("تعذر قراءة الصورة");
            drawing.setBackgroundImage(image);
            Toast.makeText(this, "تم استيراد الصورة إلى مساحة الرسم",
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "فشل استيراد الصورة: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private Bitmap decodeImportedImage(android.net.Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception("تعذر فتح الصورة");
            BitmapFactory.decodeStream(in, null, bounds);
        }

        int sample = 1;
        while (bounds.outWidth / sample > 2048 ||
                bounds.outHeight / sample > 2048) {
            sample *= 2;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception("تعذر قراءة الصورة");
            return BitmapFactory.decodeStream(in, null, options);
        }
    }

    private void setColor(int color) {
        selectedColor = color;
        eraser = false;
        drawing.setTool(color, false);
    }

    private void addTool(LinearLayout parent, String text,
                         View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setPadding(5, 0, 5, 0);
        button.setMinWidth(65);
        button.setOnClickListener(listener);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(2, 0, 2, 0);
        parent.addView(button, params);
    }

    private void saveDrawing() {
        if (drawing.getWidth() < 1 || drawing.getHeight() < 1) {
            Toast.makeText(this, "اللوحة غير جاهزة", Toast.LENGTH_SHORT).show();
            return;
        }

        Bitmap bitmap = Bitmap.createBitmap(
                drawing.getWidth(),
                drawing.getHeight(),
                Bitmap.Config.ARGB_8888);

        Canvas canvas = new Canvas(bitmap);
        drawing.draw(canvas);

        String stamp = new SimpleDateFormat(
                "yyyyMMdd_HHmmss", Locale.US).format(new Date());

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME,
                "FashionStudio_" + stamp + ".png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/FashionStudioX");

        Uri uri = null;

        try {
            uri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

            if (uri == null) throw new Exception("تعذر إنشاء ملف الصورة");

            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new Exception("تعذر فتح ملف الصورة");
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new Exception("فشل تصدير الصورة");
                }
                out.flush();
            }

            Toast.makeText(this,
                    "تم حفظ التصميم في Pictures/FashionStudioX",
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            if (uri != null) {
                getContentResolver().delete(uri, null, null);
            }
            Toast.makeText(this,
                    "فشل الحفظ: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        } finally {
            bitmap.recycle();
        }
    }

    static class Stroke {
        Path path;
        int color;
        float width;

        Stroke(int color, float width) {
            this.path = new Path();
            this.color = color;
            this.width = width;
        }
    }

    static class DrawingView extends View {
        private final ArrayList<Stroke> strokes = new ArrayList<>();
        private Bitmap backgroundImage;
        private Stroke current;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private int currentColor = Color.BLACK;
        private boolean currentEraser = false;
        private float lastX;
        private float lastY;

        DrawingView(Activity context) {
            super(context);
            setBackgroundColor(Color.WHITE);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }


        void setBackgroundImage(Bitmap image) {
            if (backgroundImage != null && !backgroundImage.isRecycled()) {
                backgroundImage.recycle();
            }
            backgroundImage = image;
            invalidate();
        }

        void setTool(int color, boolean erase) {
            currentColor = color;
            currentEraser = erase;
        }

        void undo() {
            if (!strokes.isEmpty()) {
                strokes.remove(strokes.size() - 1);
                invalidate();
            }
        }

        void clear() {
            strokes.clear();
            current = null;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(Color.WHITE);

            for (Stroke stroke : strokes) {
                paint.setColor(stroke.color);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke.width);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setAlpha(255);
                canvas.drawPath(stroke.path, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    int tool = event.getToolType(0);
                    float pressure = event.getPressure();
                    if (pressure <= 0) pressure = 1f;
                    float width = 9f;
                    if (tool == MotionEvent.TOOL_TYPE_STYLUS) {
                        width = Math.max(2f,
                                Math.min(22f, 9f * (0.4f + pressure)));
                    }
                    if (currentEraser) width = 32f;
                    current = new Stroke(
                            currentEraser ? Color.WHITE : currentColor,
                            width);
                    current.path.moveTo(x, y);
                    lastX = x;
                    lastY = y;
                    strokes.add(current);
                    invalidate();
                    return true;
                }

                case MotionEvent.ACTION_MOVE: {
                    if (current == null) return true;
                    for (int i = 0; i < event.getHistorySize(); i++) {
                        addSmoothPoint(
                                event.getHistoricalX(0, i),
                                event.getHistoricalY(0, i));
                    }
                    addSmoothPoint(x, y);
                    invalidate();
                    return true;
                }

                case MotionEvent.ACTION_UP: {
                    if (current != null) {
                        current.path.lineTo(x, y);
                        current = null;
                        invalidate();
                    }
                    performClick();
                    return true;
                }

                case MotionEvent.ACTION_CANCEL:
                    current = null;
                    invalidate();
                    return true;
            }
            return true;
        }

        private void addSmoothPoint(float x, float y) {
            float midX = (lastX + x) / 2f;
            float midY = (lastY + y) / 2f;
            current.path.quadTo(lastX, lastY, midX, midY);
            lastX = x;
            lastY = y;
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
