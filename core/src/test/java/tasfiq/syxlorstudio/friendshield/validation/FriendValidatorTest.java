package tasfiq.syxlorstudio.friendshield.validation;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FriendValidatorTest {

    @Test
    void parsesDashedAndUndashedUuids() {
        UUID expected = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        assertEquals(expected, FriendValidator.parseUuid("123e4567-e89b-12d3-a456-426614174000"));
        assertEquals(expected, FriendValidator.parseUuid("123e4567e89b12d3a456426614174000"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.parseUuid("not-a-uuid"));
    }

    @Test
    void normalizesHexColors() {
        assertEquals("#38BDF8", FriendValidator.normalizeHexColor("#38bdf8"));
        assertEquals("#FF00AA", FriendValidator.normalizeHexColor("ff00aa"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeHexColor("#12345"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeHexColor("zzzzzz"));
    }

    @Test
    void validatesUsernames() {
        assertEquals("Steve_01", FriendValidator.validateUsername("  Steve_01 "));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.validateUsername(""));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.validateUsername("NameLongerThan16Chars"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.validateUsername("Bad Name!"));
    }

    @Test
    void normalizesServerKeysSafely() {
        assertEquals("remote:play.example.com:25565", FriendValidator.normalizeServerKey("PLAY.EXAMPLE.COM."));
        assertEquals("remote:play.example.com:25565", FriendValidator.normalizeServerKey("play.example.com:25565"));
        assertEquals("remote:play.example.com:25577", FriendValidator.normalizeServerKey("remote:play.example.com:25577"));
        assertEquals("remote:[2001:db8::1]:25565", FriendValidator.normalizeServerKey("[2001:db8::1]"));
        assertEquals("remote:[2001:db8::1]:25566", FriendValidator.normalizeServerKey("[2001:db8::1]:25566"));
        assertEquals("singleplayer:my survival world", FriendValidator.normalizeServerKey("singleplayer:My Survival World"));
        assertEquals("lan:54321", FriendValidator.normalizeServerKey("lan:54321"));

        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeServerKey("play.example.com:99999"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeServerKey("../secret"));
    }

    @Test
    void rejectsPathTraversalInProfileFilenames() {
        assertEquals("squad.fhprofile", FriendValidator.normalizeProfileFileName("squad"));
        assertEquals("squad.fhprofile", FriendValidator.normalizeProfileFileName("squad.fhprofile"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeProfileFileName("../evil"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeProfileFileName("a/b.fhprofile"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeProfileFileName("a\\b"));
        assertThrows(IllegalArgumentException.class, () -> FriendValidator.normalizeProfileFileName("C:evil"));
    }
}
