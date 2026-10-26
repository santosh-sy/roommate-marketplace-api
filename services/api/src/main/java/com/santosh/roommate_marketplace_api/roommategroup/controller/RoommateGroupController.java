package com.santosh.roommate_marketplace_api.roommategroup.controller;
import com.santosh.roommate_marketplace_api.roommategroup.dto.*;
import com.santosh.roommate_marketplace_api.roommategroup.service.RoommateGroupService;
import jakarta.validation.Valid;
import org.springframework.http.*; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/roommate-groups")
public class RoommateGroupController {
 private final RoommateGroupService service; public RoommateGroupController(RoommateGroupService s){service=s;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public GroupResponse create(Authentication a,@Valid @RequestBody GroupRequest r){return service.create(a.getName(),r);}
 @GetMapping public List<GroupResponse> mine(Authentication a){return service.mine(a.getName());}
 @GetMapping("/{id}") public GroupResponse detail(Authentication a,@PathVariable Long id){return service.detail(a.getName(),id);}
 @PutMapping("/{id}") public GroupResponse update(Authentication a,@PathVariable Long id,@Valid @RequestBody GroupRequest r){return service.update(a.getName(),id,r);}
 @PostMapping("/{id}/invitations") @ResponseStatus(HttpStatus.CREATED) public InvitationResponse invite(Authentication a,@PathVariable Long id,@Valid @RequestBody InviteRequest r){return service.invite(a.getName(),id,r.inviteeUserId());}
 @GetMapping("/{id}/invitations") public List<InvitationResponse> groupInvitations(Authentication a,@PathVariable Long id){return service.groupInvitations(a.getName(),id);}
 @PostMapping("/{id}/transfer-ownership") public GroupResponse transfer(Authentication a,@PathVariable Long id,@Valid @RequestBody TransferOwnershipRequest r){return service.transfer(a.getName(),id,r.newOwnerUserId());}
 @DeleteMapping("/{id}/members/me") @ResponseStatus(HttpStatus.NO_CONTENT) public void leave(Authentication a,@PathVariable Long id){service.leave(a.getName(),id);}
 @GetMapping("/invitations/received") public List<InvitationResponse> received(Authentication a){return service.received(a.getName());}
 @PostMapping("/invitations/{id}/accept") public InvitationResponse accept(Authentication a,@PathVariable Long id){return service.accept(a.getName(),id);}
 @PostMapping("/invitations/{id}/decline") public InvitationResponse decline(Authentication a,@PathVariable Long id){return service.decline(a.getName(),id);}
 @PostMapping("/invitations/{id}/cancel") public InvitationResponse cancel(Authentication a,@PathVariable Long id){return service.cancel(a.getName(),id);}
}
