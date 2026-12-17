package com.entratier.rmul.friends;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public final class FriendReconnectManagerTest {
    @Test
    public void acceptsNumericUserId() {
        assertEquals("123456789", FriendReconnectManager.normalizeUserId(" 123456789 "));
    }

    @Test
    public void acceptsOfficialWwwProfileUrl() {
        assertEquals("24681012", FriendReconnectManager.normalizeUserId(
                "https://www.roblox.com/users/24681012/profile"));
    }

    @Test
    public void acceptsOfficialRootDomainProfileUrl() {
        assertEquals("24681012", FriendReconnectManager.normalizeUserId(
                "https://roblox.com/users/24681012/profile/"));
    }

    @Test
    public void createsCanonicalProfileUrl() {
        assertEquals("https://www.roblox.com/users/24681012/profile",
                FriendReconnectManager.profileUrl("24681012"));
    }

    @Test
    public void rejectsZeroId() {
        assertInvalid("0");
    }

    @Test
    public void rejectsNegativeId() {
        assertInvalid("-123");
    }

    @Test
    public void rejectsHttpProfileUrl() {
        assertInvalid("http://www.roblox.com/users/123/profile");
    }

    @Test
    public void rejectsLookalikeHost() {
        assertInvalid("https://www.roblox.com.example.net/users/123/profile");
    }

    @Test
    public void rejectsNonProfileUrl() {
        assertInvalid("https://www.roblox.com/games/123/example");
    }

    @Test
    public void rejectsUrlWithQueryParameters() {
        assertInvalid("https://www.roblox.com/users/123/profile?redirect=example");
    }

    @Test
    public void rejectsMalformedInput() {
        assertInvalid("not a Roblox profile");
    }

    private static void assertInvalid(String input) {
        try {
            FriendReconnectManager.normalizeUserId(input);
            fail("Expected invalid input: " + input);
        } catch (IllegalArgumentException expected) {
            // Expected validation failure.
        }
    }
}
