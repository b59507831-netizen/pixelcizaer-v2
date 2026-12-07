package com.example.pikselyardimci;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

import java.util.List;

public class PaintService extends AccessibilityService {

    public static PaintService instance;

    public interface Done {
        void onDone(boolean cancelled);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private List<float[]> pts;
    private int idx;
    private int retries;
    private volatile boolean cancel;
    private boolean running;
    private Done done;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    public void cancel() {
        cancel = true;
    }

    // pts: her eleman {x, y, sonraki dokunuşa kadar bekleme ms}
    public boolean run(List<float[]> points, Done d) {
        if (running) return false;
        running = true;
        cancel = false;
        pts = points;
        idx = 0;
        retries = 0;
        done = d;
        step();
        return true;
    }

    private void finish(boolean cancelled) {
        running = false;
        Done d = done;
        done = null;
        if (d != null) d.onDone(cancelled);
    }

    private final Runnable stepRunnable = new Runnable() {
        @Override
        public void run() {
            step();
        }
    };

    private void step() {
        if (cancel) {
            finish(true);
            return;
        }
        if (idx >= pts.size()) {
            finish(false);
            return;
        }
        GestureDescription.Builder b = new GestureDescription.Builder();
        long t = 0;
        int n = 0;
        while (idx + n < pts.size() && n < 10) {
            float[] p = pts.get(idx + n);
            Path path = new Path();
            path.moveTo(p[0], p[1]);
            b.addStroke(new GestureDescription.StrokeDescription(path, t, 40));
            t += (long) p[2];
            n++;
        }
        final int count = n;
        boolean ok = dispatchGesture(b.build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                idx += count;
                retries = 0;
                handler.postDelayed(stepRunnable, 80);
            }

            @Override
            public void onCancelled(GestureDescription g) {
                retries++;
                if (retries > 3) {
                    finish(true);
                } else {
                    handler.postDelayed(stepRunnable, 300);
                }
            }
        }, null);
        if (!ok) finish(true);
    }
}
