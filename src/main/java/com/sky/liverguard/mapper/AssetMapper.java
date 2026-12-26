package com.sky.liverguard.mapper;

import com.sky.liverguard.model.entity.AssetEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AssetMapper {

    AssetEntity findBySha256(@Param("sha256") String sha256);

    List<AssetEntity> findByIds(@Param("ids") List<String> ids);

    List<AssetEntity> findBySha256List(@Param("hashes") List<String> hashes);

    List<String> findExistingHashes(@Param("hashes") List<String> hashes);

    int insertIgnore(AssetEntity asset);

    int touchLastUsed(@Param("hashes") List<String> hashes);

    int touchLastUsedByIds(@Param("ids") List<String> ids);

    List<AssetEntity> findOrphanAssets(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

    int deleteById(@Param("id") String id);
}
