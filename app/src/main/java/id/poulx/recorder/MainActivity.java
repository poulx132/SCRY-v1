package id.poulx.recorder;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;

public class MainActivity extends Activity {
    private Spinner res, fps, rate;
    private CheckBox mic;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 48, 48, 48);
        TextView title = new TextView(this);
        title.setText("PoulX Recorder");
        title.setTextSize(24);
        l.addView(title);
        res = spinner(l, "1080p", "720p");
        fps = spinner(l, "60 FPS", "30 FPS");
        rate = spinner(l, "12 Mbps", "8 Mbps", "4 Mbps");
        mic = new CheckBox(this);
        mic.setText("Rekam mikrofon");
        l.addView(mic);
        button(l, "Mulai Rekam", this::start);
        button(l, "Jeda / Lanjut", () -> send(RecordService.PAUSE));
        button(l, "Stop & Simpan", () -> send(RecordService.STOP));
        ScrollView s = new ScrollView(this);
        s.addView(l);
        setContentView(s);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private Spinner spinner(LinearLayout l, String... items) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        l.addView(s);
        return s;
    }

    private void button(LinearLayout l, String text, Runnable r) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> r.run());
        l.addView(b);
    }

    private void send(String action) {
        if (RecordService.running) startService(new Intent(this, RecordService.class).setAction(action));
    }

    private void start() {
        if (RecordService.running) return;
        if (mic.isChecked() && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2);
            return;
        }
        startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), 3);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        if (req != 3 || result != RESULT_OK) return;
        boolean hd = res.getSelectedItemPosition() == 0;
        startForegroundService(new Intent(this, RecordService.class)
                .putExtra("code", result).putExtra("data", data)
                .putExtra("w", hd ? 1920 : 1280).putExtra("h", hd ? 1080 : 720)
                .putExtra("fps", fps.getSelectedItemPosition() == 0 ? 60 : 30)
                .putExtra("rate", new int[]{12, 8, 4}[rate.getSelectedItemPosition()] * 1000000)
                .putExtra("mic", mic.isChecked()));
        moveTaskToBack(true);
    }
}
