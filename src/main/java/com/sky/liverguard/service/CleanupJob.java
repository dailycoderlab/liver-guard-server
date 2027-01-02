package com.sky.liverguard.service;

import com.sky.liverguard.mapper.AssetMapper;
import com.sky.liverguard.mapper.HubScriptMapper;
import com.sky.liverguard.mapper.ScriptMapper;
import com.sky.liverguard.mapper.SharedScriptMapper;
import com.sky.liverguard.model.entity.AssetEntity;
import com.sky.liverguard.storage.AssetStorage;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class CleanupJob {

    private static final Logger log = LoggerFactory.getLogger(CleanupJob.class);
    private static final String CLEANUP_LOCK_KEY = "lg:lock:cleanup";

    private final SharedScriptMapper sharedScriptMapper;
    private final HubScriptMapper hubScriptMapper;
    private final ScriptMapper scriptMapper;
    private final AssetMapper assetMapper;
    private final AssetStorage assetStorage;
    private final RedissonClient redissonClient;

    public CleanupJob(
            SharedScriptMapper sharedScriptMapper,
            HubScriptMapper hubScriptMapper,
            ScriptMapper scriptMapper,
            AssetMapper assetMapper,
            AssetStorage assetStorage,
            RedissonClient redissonClient
    ) {
        this.sharedScriptMapper = sharedScriptMapper;
        this.hubScriptMapper = hubScriptMapper;
        this.scriptMapper = scriptMapper;
        this.assetMapper = assetMapper;
        this.assetStorage = assetStorage;
        this.redissonClient = redissonClient;
    }

    /**
     * Daily cleanup at 04:00 UTC guarded by a Redisson distributed lock:
     * 1. Physically remove expired shares and channel records soft-deleted over 7 days ago.
     * 2. Physically remove orphan script snapshots older than 24 hours with no channel references.
     * 3. Remove orphan PNG assets older than 24 hours from R2 and MySQL.
     */
    @Scheduled(cron = "0 0 4 * * *", zone = "UTC")
    public void cleanup() {
        RLock lock = redissonClient.getLock(CLEANUP_LOCK_KEY);
        boolean locked = false;
        try {
            locked = lock.tryLock(0, 10, TimeUnit.MINUTES);
            if (!locked) {
                log.debug("Skipping cleanup job: lock {} is held by another instance", CLEANUP_LOCK_KEY);
                return;
            }
            runCleanup();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Cleanup job interrupted while acquiring lock");
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void runCleanup() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime deletedCutoff = now.minusDays(7);

        int purgedShares = sharedScriptMapper.purgeExpiredOrDeleted(now, deletedCutoff);
        if (purgedShares > 0) {
            log.info("Purged {} expired/deleted script shares", purgedShares);
        }

        int purgedHubs = hubScriptMapper.purgeDeleted(deletedCutoff);
        if (purgedHubs > 0) {
            log.info("Purged {} deleted script hub entries", purgedHubs);
        }

        int purgedScripts = scriptMapper.purgeOrphanScripts(now.minusHours(24), 500);
        if (purgedScripts > 0) {
            log.info("Purged {} orphan script snapshots", purgedScripts);
        }

        List<AssetEntity> orphans = assetMapper.findOrphanAssets(now.minusHours(24), 200);
        int removedAssets = 0;
        for (AssetEntity asset : orphans) {
            try {
                assetStorage.deletePng(asset.getSha256());
                assetMapper.deleteById(asset.getId());
                removedAssets++;
            } catch (Exception e) {
                log.warn("Failed to remove orphan asset id={} sha256={}: {}",
                        asset.getId(), asset.getSha256(), e.getMessage());
            }
        }
        if (removedAssets > 0) {
            log.info("Removed {} orphan assets from R2 and database", removedAssets);
        }
    }
}
