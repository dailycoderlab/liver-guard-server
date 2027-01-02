package com.sky.liverguard.mapper;

import com.sky.liverguard.model.entity.ScriptEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface ScriptMapper {

    int insert(ScriptEntity entity);

    int purgeOrphanScripts(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);
}
