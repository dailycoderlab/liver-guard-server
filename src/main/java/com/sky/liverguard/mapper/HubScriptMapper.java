package com.sky.liverguard.mapper;

import com.sky.liverguard.model.entity.HubScriptEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HubScriptMapper {

    int insert(HubScriptEntity entity);

    int updateVersion(HubScriptEntity entity);

    HubScriptEntity findActiveById(@Param("id") String id);

    List<HubScriptEntity> findActivePage(
            @Param("keyword") String keyword,
            @Param("tag") String tag,
            @Param("sort") String sort,
            @Param("offset") int offset,
            @Param("limit") int limit
    );

    long countActive(
            @Param("keyword") String keyword,
            @Param("tag") String tag
    );

    List<HubScriptEntity> findActiveByUserId(@Param("userId") String userId);

    List<HubScriptEntity> findActiveByIds(@Param("ids") List<String> ids);

    List<String> findRecentTagsJson();

    int incrementDownloadCount(@Param("id") String id);

    int softDeleteById(@Param("id") String id);

    int purgeDeleted(@Param("deletedCutoff") LocalDateTime deletedCutoff);
}
