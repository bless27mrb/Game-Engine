package com.pocket.engine;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(new Engine(this, new CoinGame()));
    }

    /** Your game goes here. */
    static class CoinGame extends Engine.Scene {
        private final Engine.Body body = new Engine.Body();
        private Engine.Entity player;
        private int score, total;

        @Override public void start() {
            score = 0;
            total = 0;
            body.vx = body.vy = 0;
            body.onGround = false;
            wall(0, 600, 800);
            wall(180, 520, 100);
            wall(340, 440, 100);
            wall(500, 360, 100);
            coin(220, 490);
            coin(380, 410);
            coin(540, 330);
            coin(700, 570);
            player = add(new Engine.Entity(40, 560, 30, 30))
                    .add(body).add(new Engine.Box(Color.rgb(255, 122, 144)));
            follow = player;
            hud = "Coins: 0";
        }

        private void wall(float x, float y, float width) {
            Engine.Entity e = add(new Engine.Entity(x, y, width, 20));
            e.solid = true;
            e.add(new Engine.Box(Color.rgb(79, 209, 197)));
        }

        private void coin(float x, float y) {
            total++;
            add(new Engine.Entity(x, y, 16, 16)).add(new Engine.Box(Color.YELLOW) {
                @Override public void update(Engine.Entity e, Engine.Scene s, float dt) {
                    if (e.touches(player)) {
                        s.entities.remove(e);
                        hud = "Coins: " + ++score;
                        if (score == total) message = "You win!";
                    }
                }
            });
        }

        @Override public void update(float dt) {
            body.vx = input.right ? 180 : input.left ? -180 : 0;
            if (input.jump && body.onGround) body.vy = -520;
            if (player.y > 900) { player.x = 40; player.y = 560; body.vy = 0; }
        }
    }
}
