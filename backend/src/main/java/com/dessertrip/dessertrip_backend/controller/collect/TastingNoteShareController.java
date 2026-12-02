package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.dto.collect.TastingNoteShareResponse;
import com.dessertrip.dessertrip_backend.service.collect.CommunityShareService;
import com.dessertrip.dessertrip_backend.service.collect.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tasting-notes")
public class TastingNoteShareController {

    private final CommunityShareService communityShareService;
    private final CurrentUserService currentUser;

    public TastingNoteShareController(
            CommunityShareService communityShareService,
            CurrentUserService currentUser
    ) {
        this.communityShareService = communityShareService;
        this.currentUser = currentUser;
    }

    @PostMapping("/{noteId}/share")
    @ResponseStatus(HttpStatus.CREATED)
    public TastingNoteShareResponse share(@PathVariable Integer noteId) {
        return communityShareService.shareNote(noteId, currentUser.get());
    }
}