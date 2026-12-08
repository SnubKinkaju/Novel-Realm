package com.novelrealm.module.social.access;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.module.account.directory.UserDirectoryService;

@Service
public class SocialAccessService {

    private final JdbcClient jdbc;
    private final UserDirectoryService directory;

    SocialAccessService(JdbcClient jdbc, UserDirectoryService directory) {
        this.jdbc = jdbc;
        this.directory = directory;
    }

    public long viewer(String email) {
        return directory.requireIdByEmail(email);
    }

    /** Relationship and preference writers must acquire member locks in the same order to avoid deadlocks. */
    public void lockMembers(long viewer, long member) {
        List<Long> locked = jdbc.sql("SELECT id FROM users WHERE id IN (?, ?) ORDER BY id FOR NO KEY UPDATE")
                .params(viewer, member).query((r, i) -> r.getLong(1)).list();

        if (!locked.contains(member) || !locked.contains(viewer)) {
            throw unavailable();
        }
    }

    public void lockOther(long viewer, long member) {
        if (viewer == member) {
            throw invalid("Choisissez un autre membre.");
        }

        lockMembers(viewer, member);
    }

    public void requireReadable(long viewer, long member) {
        boolean allowed = jdbc.sql("SELECT EXISTS (SELECT 1 FROM users WHERE id = ? AND social_can_read(?, id))")
                .params(member, viewer).query(Boolean.class).single();

        if (!allowed) {
            throw unavailable();
        }
    }

    public static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource indisponible.");
    }

    public static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
