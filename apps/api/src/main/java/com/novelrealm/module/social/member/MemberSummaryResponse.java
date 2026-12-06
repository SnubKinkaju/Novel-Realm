package com.novelrealm.module.social.member;

import java.sql.ResultSet;
import java.sql.SQLException;

import org.jspecify.annotations.Nullable;

/** A query that builds it selects {@code follows_you} and {@code private_profile} besides the identity. */
public record MemberSummaryResponse(long id, String pseudo, @Nullable String avatarUrl, @Nullable String bio,
        MemberRelationStatus relation, boolean followsYou, boolean privateProfile) {

    public enum MemberRelationStatus { SELF, NONE, REQUESTED, FOLLOWING }

    public static MemberSummaryResponse from(ResultSet row) throws SQLException {
        return new MemberSummaryResponse(row.getLong("id"), row.getString("pseudo"), row.getString("avatar_url"),
                row.getString("bio"), MemberRelationStatus.valueOf(row.getString("relation")),
                row.getBoolean("follows_you"), row.getBoolean("private_profile"));
    }
}
