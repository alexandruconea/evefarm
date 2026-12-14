package com.evefarm.service;

import com.evefarm.db.dao.EntityNameCacheDao;
import com.evefarm.esi.IdLookup;
import com.evefarm.esi.UniverseApi;
import com.evefarm.esi.dto.UniverseNameDto;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class EntityNameCacheService {

    private static final Logger LOG = Logger.getLogger(EntityNameCacheService.class.getName());
    private static final Duration MAX_AGE = Duration.ofDays(7);

    private final UniverseApi universeApi;
    private final EntityNameCacheDao entityNameCacheDao;

    public EntityNameCacheService(UniverseApi universeApi, EntityNameCacheDao entityNameCacheDao) {
        this.universeApi = universeApi;
        this.entityNameCacheDao = entityNameCacheDao;
    }

    public void resolveEntities(Collection<Long> entityIds) {
        List<Long> positiveIds = entityIds.stream().filter(id -> id > 0).distinct().toList();
        Set<Long> recent = entityNameCacheDao.findIdsCheckedSince(positiveIds, Instant.now().minus(MAX_AGE));
        List<Long> toLookUp = positiveIds.stream().filter(id -> !recent.contains(id)).toList();
        if (toLookUp.isEmpty()) {
            return;
        }
        Set<Long> outdated = entityNameCacheDao.findExistingIds(toLookUp);
        lookUp(toLookUp.stream().filter(id -> !outdated.contains(id)).toList(),
                id -> entityNameCacheDao.upsert(id, "#" + id, "unknown"));
        lookUp(toLookUp.stream().filter(outdated::contains).toList(), entityNameCacheDao::markChecked);
    }

    private void lookUp(List<Long> ids, LongConsumer whenNotNamed) {
        if (ids.isEmpty()) {
            return;
        }
        try {
            List<UniverseNameDto> resolved = IdLookup.skippingInvalidIds(ids, universeApi::resolveNames);
            Set<Long> resolvedIds = resolved.stream().map(UniverseNameDto::id).collect(Collectors.toSet());
            for (UniverseNameDto dto : resolved) {
                entityNameCacheDao.upsert(dto.id(), dto.name(), dto.category());
            }
            for (Long id : ids) {
                if (!resolvedIds.contains(id)) {
                    whenNotNamed.accept(id);
                }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to resolve entity names", e);
        }
    }

    public Map<Long, String> resolveEntityNames(Collection<Long> entityIds) {
        resolveEntities(entityIds);
        Map<Long, String> result = new LinkedHashMap<>();
        entityIds.stream()
                .filter(id -> id > 0)
                .distinct()
                .forEach(id -> entityNameCacheDao.findName(id).ifPresent(name -> result.put(id, name)));
        return result;
    }
}
