package com.pocket.engine;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import java.util.ArrayList;
import java.util.List;

public class Engine extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    /** An ability you attach to an entity. */
    public static abstract class Component {
        public void update(Entity e, Scene s, float dt) {}
        public void draw(Entity e, Canvas c, Paint p) {}
    }

    /** Anything in a scene: player, coin, wall. */
    public static class Entity {
        public float x, y, w, h;
        public boolean solid;
        private final List<Component> parts = new ArrayList<>();
        public Entity(float x, float y, float w, float h) {
            this.x = x; this.y = y; this.w = w; this.h = h;
        }
        public Entity add(Component part) { parts.add(part); return this; }
        public boolean touches(Entity o) {
            return x < o.x + o.w && x + w > o.x && y < o.y + o.h && y + h > o.y;
        }
    }

    /** A coloured rectangle. */
    public static class Box extends Component {
        private final int color;
        public Box(int color) { this.color = color; }
        @Override public void draw(Entity e, Canvas c, Paint p) {
            p.setColor(color);
            c.drawRect(e.x, e.y, e.x + e.w, e.y + e.h, p);
        }
    }

    /** Gravity, movement and collisions with solid entities. */
    public static class Body extends Component {
        public float vx, vy, gravity = 1400;
        public boolean onGround;
        @Override public void update(Entity e, Scene s, float dt) {
            e.x += vx * dt;
            for (Entity o : s.entities)
                if (o != e && o.solid && e.touches(o))
                    e.x = vx > 0 ? o.x - e.w : o.x + o.w;
            vy += gravity * dt;
            e.y += vy * dt;
            onGround = false;
            for (Entity o : s.entities)
                if (o != e && o.solid && e.touches(o)) {
                    if (vy > 0) { e.y = o.y - e.h; onGround = true; }
                    else e.y = o.y + o.h;
                    vy = 0;
                }
        }
    }

    public static class Input {
        public volatile boolean left, right, jump;
    }

    /** A level or screen. Extend this to make a game. */
    public static abstract class Scene {
        public final List<Entity> entities = new ArrayList<>();
        public final Input input = new Input();
        public Entity follow;
        public String hud = "";
        /** Set this to pause the game and show a message. Tap to restart. */
        public String message;
        public Entity add(Entity e) { entities.add(e); return e; }
        public abstract void start();
        public void update(float dt) {}
    }

    private final Scene scene;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private volatile boolean running, restart;
    private Thread thread;

    public Engine(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        scene.start();
        getHolder().addCallback(this);
    }

    @Override public void surfaceCreated(SurfaceHolder h) {
        running = true;
        thread = new Thread(this);
        thread.start();
    }

    @Override public void surfaceChanged(SurfaceHolder h, int f, int width, int height) {}

    @Override public void surfaceDestroyed(SurfaceHolder h) {
        running = false;
        try { thread.join(); } catch (InterruptedException ignored) {}
    }

    @Override public void run() {
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = Math.min((now - last) / 1e9f, 1 / 30f);
            last = now;
            if (restart) {
                restart = false;
                scene.entities.clear();
                scene.follow = null;
                scene.message = null;
                scene.start();
            }
            if (scene.message == null) {
                for (Entity e : new ArrayList<>(scene.entities))
                    for (Component part : e.parts) part.update(e, scene, dt);
                scene.update(dt);
            }
            render();
        }
    }

    private void render() {
        Canvas c = getHolder().lockCanvas();
        if (c == null) return;
        float scale = getWidth() / 360f;
        float viewH = getHeight() / scale;
        c.drawColor(Color.rgb(33, 29, 77));
        c.save();
        c.scale(scale, scale);
        c.save();
        Entity f = scene.follow;
        if (f != null) c.translate(180 - f.x - f.w / 2, viewH * 0.45f - f.y);
        for (Entity e : scene.entities)
            for (Component part : e.parts) part.draw(e, c, paint);
        c.restore();

        // Built-in score and touch buttons
        paint.setColor(Color.WHITE);
        paint.setTextSize(18);
        c.drawText(scene.hud, 12, 30, paint);
        button(c, 0, "LEFT", scene.input.left, viewH);
        button(c, 1, "RIGHT", scene.input.right, viewH);
        button(c, 2, "JUMP", scene.input.jump, viewH);

        if (scene.message != null) {
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(Color.WHITE);
            paint.setTextSize(42);
            c.drawText(scene.message, 180, viewH * 0.3f, paint);
            paint.setTextSize(20);
            c.drawText("Tap to play again", 180, viewH * 0.3f + 36, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        c.restore();
        getHolder().unlockCanvasAndPost(c);
    }

    private void button(Canvas c, int i, String label, boolean pressed, float viewH) {
        float x = i * 120 + 8;
        paint.setColor(pressed ? Color.rgb(255, 122, 144) : Color.rgb(70, 64, 130));
        c.drawRoundRect(x, viewH - 100, x + 104, viewH - 20, 16, 16, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(18);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(label, x + 52, viewH - 54, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        boolean left = false, right = false, jump = false;
        int action = ev.getActionMasked();
        if (scene.message != null && action == MotionEvent.ACTION_DOWN) restart = true;
        for (int i = 0; i < ev.getPointerCount(); i++) {
            boolean lifted = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                    || (action == MotionEvent.ACTION_POINTER_UP && i == ev.getActionIndex());
            if (lifted || ev.getY(i) < getHeight() * 0.75f) continue;
            float x = ev.getX(i) / getWidth();
            if (x < 0.33f) left = true;
            else if (x < 0.66f) right = true;
            else jump = true;
        }
        scene.input.left = left;
        scene.input.right = right;
        scene.input.jump = jump;
        return true;
    }
}
