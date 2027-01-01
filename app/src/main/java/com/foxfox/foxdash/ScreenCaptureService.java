package com.foxfox.foxdash;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.MediaStore;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.io.OutputStream;
import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_DATA = "projection_data";
    public static final String ACTION_AUTO = "com.foxfox.foxdash.AUTO";
    public static final String ACTION_BURST = "com.foxfox.foxdash.BURST";
    public static final String EXTRA_AUTO = "auto_enabled";
    public static volatile boolean isRunning = false;

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private volatile boolean auto = false;
    private long lastTap = 0;
    private long lastNotice = 0;
    private int burstRemaining = 0;
    private long lastBurstFrame = 0;
    private int burstNumber = 0;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(41, makeNotification("Анализ экрана активен"));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_AUTO.equals(intent.getAction())) {
            auto = intent.getBooleanExtra(EXTRA_AUTO, false);
            updateNotification(auto ? "Автопрыжок включён" : "Анализ без автопрыжков");
            return START_STICKY;
        }
        if (intent != null && ACTION_BURST.equals(intent.getAction())) {
            if (!isRunning) {
                updateNotification("Сначала запусти захват экрана");
            } else {
                burstRemaining = 5;
                burstNumber = 0;
                lastBurstFrame = 0;
                updateNotification("Снимаю серию: 0/5");
            }
            return START_STICKY;
        }
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }

        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        Intent data;
        if (Build.VERSION.SDK_INT >= 33) data = intent.getParcelableExtra(EXTRA_DATA, Intent.class);
        else data = intent.getParcelableExtra(EXTRA_DATA);
        if (data == null) { stopSelf(); return START_NOT_STICKY; }

        try {
            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, data);
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stopSelf(); }
            }, null);

            DisplayMetrics metrics = new DisplayMetrics();
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (Build.VERSION.SDK_INT >= 30) {
                android.view.Display d = getDisplay();
                d.getRealMetrics(metrics);
            } else {
                wm.getDefaultDisplay().getRealMetrics(metrics);
            }
            int width = metrics.widthPixels;
            int height = metrics.heightPixels;
            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
            display = projection.createVirtualDisplay("FoxDashCapture", width, height,
                    metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    reader.getSurface(), null, null);
            reader.setOnImageAvailableListener(r -> analyze(r), null);
            isRunning = true;
        } catch (Exception e) {
            updateNotification("Ошибка захвата экрана");
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void analyze(ImageReader source) {
        Image image = null;
        try {
            image = source.acquireLatestImage();
            if (image == null) return;
            ByteBuffer buffer = image.getPlanes()[0].getBuffer();
            int pixelStride = image.getPlanes()[0].getPixelStride();
            int rowStride = image.getPlanes()[0].getRowStride();
            int width = image.getWidth();
            int height = image.getHeight();

            if (burstRemaining > 0) {
                long now = System.currentTimeMillis();
                if (now - lastBurstFrame >= 350) {
                    saveBurstFrame(buffer, pixelStride, rowStride, width, height);
                    lastBurstFrame = now;
                }
            }

            int x1 = (int)(width * 0.58f), x2 = (int)(width * 0.84f);
            int y1 = (int)(height * 0.58f), y2 = (int)(height * 0.88f);
            long sum = 0, sumSq = 0;
            int count = 0;
            int stepX = Math.max(2, width / 180);
            int stepY = Math.max(2, height / 180);
            for (int y = y1; y < y2; y += stepY) {
                for (int x = x1; x < x2; x += stepX) {
                    int offset = y * rowStride + x * pixelStride;
                    if (offset + 2 >= buffer.limit()) continue;
                    int red = buffer.get(offset) & 255;
                    int green = buffer.get(offset + 1) & 255;
                    int blue = buffer.get(offset + 2) & 255;
                    int gray = (red * 30 + green * 59 + blue * 11) / 100;
                    sum += gray;
                    sumSq += gray * gray;
                    count++;
                }
            }
            if (count == 0) return;
            double mean = (double)sum / count;
            double variance = (double)sumSq / count - mean * mean;
            boolean obstacleLike = variance > 1250.0;
            long now = System.currentTimeMillis();

            if (auto && obstacleLike && now - lastTap > 520) {
                TapAccessibilityService service = TapAccessibilityService.instance;
                if (service != null && service.tapAt(width * 0.5f, height * 0.78f)) lastTap = now;
            }
            if (now - lastNotice > 2500) {
                updateNotification(obstacleLike ? "Контрастный объект впереди" : "Экран анализируется");
                lastNotice = now;
            }
        } catch (Exception ignored) {
        } finally {
            if (image != null) image.close();
        }
    }

    private void saveBurstFrame(ByteBuffer source, int pixelStride, int rowStride, int width, int height) {
        Bitmap bitmap = null;
        try {
            int[] pixels = new int[width * height];
            ByteBuffer buffer = source.duplicate();
            for (int y = 0; y < height; y++) {
                int row = y * rowStride;
                for (int x = 0; x < width; x++) {
                    int offset = row + x * pixelStride;
                    int r = buffer.get(offset) & 255;
                    int g = buffer.get(offset + 1) & 255;
                    int b = buffer.get(offset + 2) & 255;
                    int a = buffer.get(offset + 3) & 255;
                    pixels[y * width + x] = (a << 24) | (r << 16) | (g << 8) | b;
                }
            }
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height);

            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "FoxDash_" + System.currentTimeMillis() + "_" + (burstNumber + 1) + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FoxDash");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            android.net.Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("Не удалось создать файл");
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null || !bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out))
                    throw new Exception("Не удалось сохранить кадр");
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
            }
            burstNumber++;
            burstRemaining--;
            updateNotification("Скриншоты FoxDash: " + burstNumber + "/5");
            if (burstRemaining == 0) updateNotification("Готово: 5 кадров в Pictures/FoxDash");
        } catch (Exception e) {
            burstRemaining = 0;
            updateNotification("Ошибка сохранения скриншота");
        } finally {
            if (bitmap != null) bitmap.recycle();
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel("fox_capture", "FoxDash анализ", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }
    private Notification makeNotification(String text) {
        if (Build.VERSION.SDK_INT >= 26)
            return new Notification.Builder(this, "fox_capture").setContentTitle("FoxDash AI").setContentText(text).setSmallIcon(android.R.drawable.ic_media_play).build();
        return new Notification.Builder(this).setContentTitle("FoxDash AI").setContentText(text).setSmallIcon(android.R.drawable.ic_media_play).build();
    }
    private void updateNotification(String text) {
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(41, makeNotification(text));
    }
    @Override public void onDestroy() {
        isRunning = false;
        auto = false;
        burstRemaining = 0;
        if (display != null) display.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}