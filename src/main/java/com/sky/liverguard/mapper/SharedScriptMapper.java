package com.sky.liverguard.mapper;

import com.sky.liverguard.model.entity.SharedScriptEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface SharedScriptMapper {

    int insert(SharedScriptEntity entity);

    SharedScriptEntity findActiveByCode(@Param("code") String code);

    List<SharedScriptEntity> findActiveByUserId(@Param("userId") String userId);

    int incrementDownloadCount(@Param("code") String code);

    int softDeleteByCode(@Param("code") String code);

    int purgeExpiredOrDeleted(@Param("now") LocalDateTime now, @Param("deletedCutoff") LocalDateTime deletedCutoff);
}
