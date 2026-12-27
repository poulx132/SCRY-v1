package id.poulx.recorder;

import android.app.*;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.widget.Toast;

public class RecordService extends Service {
    static final String STOP = "stop", PAUSE = "pause";
    static boolean running;
    private MediaProjection projection;
    private VirtualDisplay display;
    private MediaRecorder recorder;
    private ParcelFileDescriptor file;
    private Uri uri;
    private boolean paused, started;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null || STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (PAUSE.equals(i.getAction())) {
            if (started) { if (paused) recorder.resume(); else recorder.pause(); paused = !paused; }
            return START_NOT_STICKY;
        }
        boolean mic = i.getBooleanExtra("mic", false);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("rec", "Rekaman", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "rec")
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("PoulX Recorder sedang merekam")
                .addAction(action("Jeda / Lanjut", PAUSE, 1))
                .addAction(action("Stop", STOP, 2))
                .build();
        int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
        if (mic && Build.VERSION.SDK_INT >= 30) type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        startForeground(1, n, type);
        running = true;
        try {
            record(i, mic);
        } catch (Exception e) {
            Toast.makeText(this, "Gagal merekam: " + e.getMessage(), Toast.LENGTH_LONG).show();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private Notification.Action action(String label, String a, int code) {
        PendingIntent p = PendingIntent.getService(this, code,
                new Intent(this, RecordService.class).setAction(a), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(null, label, p).build();
    }

    private void record(Intent i, boolean mic) throws Exception {
        int w = i.getIntExtra("w", 1280), h = i.getIntExtra("h", 720);
        ContentValues v = new ContentValues();
        v.put(MediaStore.Video.Media.DISPLAY_NAME, "PoulX_" + System.currentTimeMillis() + ".mp4");
        v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        v.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/PoulX");
        uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
        file = getContentResolver().openFileDescriptor(uri, "rw");

        recorder = new MediaRecorder();
        if (mic) recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setOutputFile(file.getFileDescriptor());
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        recorder.setVideoSize(w, h);
        recorder.setVideoFrameRate(i.getIntExtra("fps", 30));
        recorder.setVideoEncodingBitRate(i.getIntExtra("rate", 8000000));
        if (mic) {
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(128000);
        }
        recorder.prepare();

        projection = getSystemService(MediaProjectionManager.class)
                .getMediaProjection(i.getIntExtra("code", 0), (Intent) i.getParcelableExtra("data"));
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { stopSelf(); }
        }, new Handler(Looper.getMainLooper()));
        display = projection.createVirtualDisplay("poulx", w, h, getResources().getDisplayMetrics().densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder.getSurface(), null, null);
        recorder.start();
        started = true;
    }

    @Override public void onDestroy() {
        running = false;
        boolean saved = false;
        if (started) try { recorder.stop(); saved = true; } catch (RuntimeException ignored) { }
        started = false;
        if (recorder != null) recorder.release();
        if (display != null) display.release();
        if (projection != null) projection.stop();
        try { if (file != null) file.close(); } catch (Exception ignored) { }
        if (uri != null && !saved) getContentResolver().delete(uri, null, null);
        if (saved) Toast.makeText(this, "Tersimpan di Movies/PoulX", Toast.LENGTH_LONG).show();
    }
}
