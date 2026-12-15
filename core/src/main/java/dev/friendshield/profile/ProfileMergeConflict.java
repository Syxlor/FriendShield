package dev.friendshield.profile;

import dev.friendshield.model.FriendRecord;

import java.util.List;

/**
 * Describes a merge conflict between an existing local friend record and an incoming profile friend.
 */
public record ProfileMergeConflict(
        FriendRecord existingFriend,
        FriendRecord incomingFriend,
        String matchBasis,
        List<String> differences
) {
}
