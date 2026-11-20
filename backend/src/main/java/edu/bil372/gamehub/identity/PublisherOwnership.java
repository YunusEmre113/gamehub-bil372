package edu.bil372.gamehub.identity;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PublisherOwnership {
    private final CurrentActor actor;
    private final AuthRepository users;

    public PublisherOwnership(CurrentActor actor, AuthRepository users) {
        this.actor = actor;
        this.users = users;
    }

    public void requireOwner(long publisherId) {
        long userId = actor.requireActive().userId();
        if (!users.ownsPublisher(userId, publisherId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Yayıncı bulunamadı.");
        }
    }
}
