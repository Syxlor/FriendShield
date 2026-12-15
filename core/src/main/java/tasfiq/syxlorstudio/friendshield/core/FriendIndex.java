package tasfiq.syxlorstudio.friendshield.core;

import tasfiq.syxlorstudio.friendshield.model.FriendRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable indexed snapshot of friend records for O(1)-average hot-path lookups.
 */
public final class FriendIndex {
    private static final FriendIndex EMPTY = new FriendIndex(List.of());

    private final List<FriendRecord> allFriends;
    private final Map<UUID, List<FriendRecord>> byUuid;
    private final Map<String, List<FriendRecord>> byLowerPrimaryUsername;
    private final Map<UUID, FriendRecord> byRecordId;

    private FriendIndex(List<FriendRecord> records) {
        this.allFriends = List.copyOf(records);
        Map<UUID, List<FriendRecord>> uuidMap = new HashMap<>();
        Map<String, List<FriendRecord>> nameMap = new HashMap<>();
        Map<UUID, FriendRecord> idMap = new HashMap<>();

        for (FriendRecord record : records) {
            idMap.put(record.recordId(), record);
            if (record.identity().uuid() != null) {
                uuidMap.computeIfAbsent(record.identity().uuid(), ignored -> new ArrayList<>(1)).add(record);
            }
            String lowerName = record.identity().lowerPrimaryUsername();
            nameMap.computeIfAbsent(lowerName, ignored -> new ArrayList<>(1)).add(record);
        }

        uuidMap.replaceAll((k, v) -> Collections.unmodifiableList(v));
        nameMap.replaceAll((k, v) -> Collections.unmodifiableList(v));

        this.byUuid = Collections.unmodifiableMap(uuidMap);
        this.byLowerPrimaryUsername = Collections.unmodifiableMap(nameMap);
        this.byRecordId = Collections.unmodifiableMap(idMap);
    }

    public static FriendIndex empty() {
        return EMPTY;
    }

    public static FriendIndex of(List<FriendRecord> records) {
        if (records == null || records.isEmpty()) {
            return EMPTY;
        }
        return new FriendIndex(records);
    }

    public List<FriendRecord> allFriends() {
        return allFriends;
    }

    public List<FriendRecord> findByUuid(UUID uuid) {
        if (uuid == null) {
            return List.of();
        }
        return byUuid.getOrDefault(uuid, List.of());
    }

    public List<FriendRecord> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return List.of();
        }
        return byLowerPrimaryUsername.getOrDefault(username.trim().toLowerCase(Locale.ROOT), List.of());
    }

    public FriendRecord findByRecordId(UUID recordId) {
        return recordId == null ? null : byRecordId.get(recordId);
    }
}
