package org.example.mmo.item.skill;

public record SkillActivationResult(Status status,
                                    long cooldownRemainingMs,
                                    String powerId) {

    private enum Status { SUCCESS, ON_COOLDOWN, UNSUPPORTED }

    public static final SkillActivationResult UNSUPPORTED =
            new SkillActivationResult(Status.UNSUPPORTED, 0L, null);

    public static SkillActivationResult success(String powerId) {
        return new SkillActivationResult(Status.SUCCESS, 0L, powerId);
    }

    public static SkillActivationResult onCooldown(String powerId, long remainingMs) {
        return new SkillActivationResult(Status.ON_COOLDOWN, Math.max(0L, remainingMs), powerId);
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public boolean isOnCooldown() {
        return status == Status.ON_COOLDOWN;
    }
}
