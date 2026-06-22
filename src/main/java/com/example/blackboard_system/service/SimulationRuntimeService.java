package com.example.blackboard_system.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class SimulationRuntimeService {

    private static final String PAUSED_KEY = "simulation:runtime:paused";

    private final StringRedisTemplate stringRedisTemplate;

    public SimulationRuntimeService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public boolean isPaused() {
        String value = stringRedisTemplate.opsForValue().get(PAUSED_KEY);
        return "true".equalsIgnoreCase(value);
    }

    public void setPaused(boolean paused) {
        stringRedisTemplate.opsForValue().set(PAUSED_KEY, Boolean.toString(paused));
    }

    public void reset() {
        setPaused(false);
    }
}
