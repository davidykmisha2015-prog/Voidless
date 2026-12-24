package com.voidless.ui.animation;

/**
 * Critically/lightly damped spring scalar for responsive tactile UI motion
 * (hover lift, cursor parallax, press compression).
 */
public final class SpringValue {
    private float value;
    private float velocity;
    private float target;
    private final float stiffness;
    private final float damping;

    public SpringValue(float initial, float stiffness, float damping) {
        this.value = initial;
        this.target = initial;
        this.velocity = 0.0f;
        this.stiffness = stiffness;
        this.damping = damping;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public void snap(float value) {
        this.value = value;
        this.target = value;
        this.velocity = 0.0f;
    }

    public void impulse(float deltaVelocity) {
        this.velocity += deltaVelocity;
    }

    public void update(float dt) {
        // Clamp dt so tab-switching or frame hitches never destabilize the integrator
        float clampedDt = Math.min(Math.max(dt, 0.0001f), 0.05f);
        int subSteps = clampedDt > 0.016f ? 2 : 1;
        float step = clampedDt / subSteps;

        for (int i = 0; i < subSteps; i++) {
            float force = (target - value) * stiffness;
            float accel = force - velocity * damping;
            velocity += accel * step;
            value += velocity * step;
        }

        if (Math.abs(target - value) < 0.0005f && Math.abs(velocity) < 0.0005f) {
            value = target;
            velocity = 0.0f;
        }
    }

    public float get() {
        return value;
    }

    public float getTarget() {
        return target;
    }
}
