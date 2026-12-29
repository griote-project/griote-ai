package com.grioteproject.ai.api.answer;

import com.grioteproject.ai.api.ApiProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Replay needs Valkey, shared by the replicas; without it a cut stream is resumed from the history. */
@Configuration
class AnswerReplayConfig {

    @Bean
    AnswerReplay answerReplay(@Value("${griote.valkey.enabled:false}") boolean valkey, ObjectProvider<StringRedisTemplate> templates,
                              ApiProperties properties) {
        return valkey ? new ValkeyAnswerReplay(templates.getObject(), properties.replayRetention()) : AnswerReplay.NONE;
    }
}
