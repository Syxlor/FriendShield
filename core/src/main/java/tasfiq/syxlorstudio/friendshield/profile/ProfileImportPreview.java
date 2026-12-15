package tasfiq.syxlorstudio.friendshield.profile;

import tasfiq.syxlorstudio.friendshield.model.FriendRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Non-mutating preview of merging an imported {@link ProfileDocument} with the local friend list.
 */
public final class ProfileImportPreview {
    private final ProfileDocument profile;
    private final List<FriendRecord> existingFriends;
    private final List<String> warnings;
    private final List<FriendRecord> toAdd;
    private final List<FriendRecord> unchanged;
    private final List<ProfileMergeConflict> conflicts;
    private final List<FriendRecord> keptSeparate;

    public ProfileImportPreview(
            ProfileDocument profile,
            List<FriendRecord> existingFriends,
            List<String> warnings,
            List<FriendRecord> toAdd,
            List<FriendRecord> unchanged,
            List<ProfileMergeConflict> conflicts,
            List<FriendRecord> keptSeparate
    ) {
        this.profile = profile;
        this.existingFriends = List.copyOf(existingFriends);
        this.warnings = List.copyOf(warnings);
        this.toAdd = List.copyOf(toAdd);
        this.unchanged = List.copyOf(unchanged);
        this.conflicts = List.copyOf(conflicts);
        this.keptSeparate = List.copyOf(keptSeparate);
    }

    public ProfileDocument profile() {
        return profile;
    }

    public List<String> warnings() {
        return warnings;
    }

    public List<FriendRecord> toAdd() {
        return toAdd;
    }

    public List<FriendRecord> unchanged() {
        return unchanged;
    }

    public List<ProfileMergeConflict> conflicts() {
        return conflicts;
    }

    public List<FriendRecord> keptSeparate() {
        return keptSeparate;
    }

    public List<FriendRecord> buildMergedResult(MergeConflictPolicy policy, long nowEpochMs) {
        Map<UUID, FriendRecord> byRecordId = new LinkedHashMap<>();
        for (FriendRecord existing : existingFriends) {
            byRecordId.put(existing.recordId(), existing);
        }
        if (policy == MergeConflictPolicy.PREFER_INCOMING) {
            for (ProfileMergeConflict conflict : conflicts) {
                FriendRecord existing = conflict.existingFriend();
                FriendRecord incoming = conflict.incomingFriend();
                FriendRecord updated = new FriendRecord(
                        existing.schemaVersion(),
                        existing.recordId(),
                        incoming.displayName(),
                        incoming.identity(),
                        incoming.scope(),
                        incoming.settings(),
                        existing.createdAtEpochMs(),
                        nowEpochMs
                );
                byRecordId.put(existing.recordId(), updated);
            }
        }
        List<FriendRecord> result = new ArrayList<>(byRecordId.values());
        result.addAll(toAdd);
        result.addAll(keptSeparate);
        return List.copyOf(result);
    }
}
