package com.sky.liverguard.util;

import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import com.sky.liverguard.config.AppProperties;
import org.springframework.stereotype.Component;

/**
 * Global fixed-length (19 digits), time-ordered numeric string ID generator based on Hutool Snowflake.
 */
@Component
public class IdGenerator {

    private final Snowflake snowflake;

    public IdGenerator(AppProperties properties) {
        AppProperties.Snowflake cfg = properties.getSnowflake();
        this.snowflake = IdUtil.getSnowflake(cfg.getWorkerId(), cfg.getDatacenterId());
    }

    public String nextId() {
        return snowflake.nextIdStr();
    }
}
