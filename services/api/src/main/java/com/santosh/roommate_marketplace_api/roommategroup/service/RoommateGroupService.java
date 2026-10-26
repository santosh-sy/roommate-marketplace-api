package com.santosh.roommate_marketplace_api.roommategroup.service;

import com.santosh.roommate_marketplace_api.common.exception.*;
import com.santosh.roommate_marketplace_api.roommategroup.dto.*;
import com.santosh.roommate_marketplace_api.roommategroup.entity.*;
import com.santosh.roommate_marketplace_api.roommategroup.repository.*;
import com.santosh.roommate_marketplace_api.user.entity.User;
import com.santosh.roommate_marketplace_api.user.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class RoommateGroupService {
    private final RoommateGroupRepository groups; private final GroupMembershipRepository memberships;
    private final GroupInvitationRepository invitations; private final UserRepository users;
    public RoommateGroupService(RoommateGroupRepository g, GroupMembershipRepository m, GroupInvitationRepository i, UserRepository u) { groups=g; memberships=m; invitations=i; users=u; }

    @Transactional
    public GroupResponse create(String email, GroupRequest request) {
        validate(request); User owner=user(email); var group=new RoommateGroup(); apply(group, request); group.setOwner(owner); groups.save(group);
        var membership=new GroupMembership(); membership.setGroup(group); membership.setUser(owner); membership.setRole(GroupRole.OWNER); memberships.save(membership);
        return response(group);
    }
    @Transactional(readOnly=true) public List<GroupResponse> mine(String email) { return memberships.findByUserEmailIgnoreCaseOrderByJoinedAtDesc(email).stream().map(m -> response(m.getGroup())).toList(); }
    @Transactional(readOnly=true) public GroupResponse detail(String email, Long id) { requireMember(id,email); return response(group(id)); }
    @Transactional
    public GroupResponse update(String email, Long id, GroupRequest request) { validate(request); var group=group(id); requireOwner(group,email); apply(group,request); groups.saveAndFlush(group); return response(group); }
    @Transactional
    public InvitationResponse invite(String email, Long groupId, Long inviteeId) {
        var group=group(groupId); User inviter=requireOwner(group,email); User invitee=users.findById(inviteeId).orElseThrow(() -> new ResourceNotFoundException("Invitee not found"));
        if (memberships.existsByGroupIdAndUserId(groupId,inviteeId)) throw new ConflictException("User is already a group member");
        if (!invitee.getProfile().isRoommateProfileVisible()) throw new ResourceNotFoundException("Invitee not found");
        if (invitations.existsByGroupIdAndInviteeIdAndStatus(groupId,inviteeId,InvitationStatus.PENDING)) throw new ConflictException("A pending invitation already exists");
        var invitation=new GroupInvitation(); invitation.setGroup(group); invitation.setInviter(inviter); invitation.setInvitee(invitee);
        try { invitations.saveAndFlush(invitation); } catch (DataIntegrityViolationException ex) { throw new ConflictException("A pending invitation or membership already exists"); }
        return InvitationResponse.from(invitation);
    }
    @Transactional(readOnly=true) public List<InvitationResponse> received(String email) { return invitations.findByInviteeEmailIgnoreCaseOrderByCreatedAtDesc(email).stream().map(InvitationResponse::from).toList(); }
    @Transactional(readOnly=true) public List<InvitationResponse> groupInvitations(String email, Long groupId) { requireOwner(group(groupId),email); return invitations.findByGroupIdOrderByCreatedAtDesc(groupId).stream().map(InvitationResponse::from).toList(); }
    @Transactional public InvitationResponse accept(String email, Long id) { return decide(email,id,InvitationStatus.ACCEPTED); }
    @Transactional public InvitationResponse decline(String email, Long id) { return decide(email,id,InvitationStatus.DECLINED); }
    @Transactional
    public InvitationResponse cancel(String email, Long id) { var i=invitation(id); requireOwner(i.getGroup(),email); if(i.getStatus()==InvitationStatus.CANCELLED)return InvitationResponse.from(i); if(i.getStatus()!=InvitationStatus.PENDING)throw new ConflictException("Only pending invitations can be cancelled"); i.setStatus(InvitationStatus.CANCELLED); return InvitationResponse.from(invitations.saveAndFlush(i)); }
    @Transactional
    public void leave(String email, Long groupId) { var m=requireMember(groupId,email); if(m.getRole()==GroupRole.OWNER) throw new ConflictException("Transfer ownership before leaving the group"); memberships.delete(m); memberships.flush(); }
    @Transactional
    public GroupResponse transfer(String email, Long groupId, Long newOwnerId) { var group=group(groupId); User old=requireOwner(group,email); var next=memberships.findByGroupIdAndUserId(groupId,newOwnerId).orElseThrow(() -> new BadRequestException("New owner must already be a group member")); var current=memberships.findByGroupIdAndUserId(groupId,old.getId()).orElseThrow(); current.setRole(GroupRole.MEMBER); next.setRole(GroupRole.OWNER); group.setOwner(next.getUser()); memberships.save(current); memberships.save(next); groups.saveAndFlush(group); return response(group); }

    private InvitationResponse decide(String email, Long id, InvitationStatus decision) { var i=invitation(id); if(!i.getInvitee().getEmail().equalsIgnoreCase(email))throw new AccessDeniedException("Access denied"); if(i.getStatus()==decision)return InvitationResponse.from(i); if(i.getStatus()!=InvitationStatus.PENDING)throw new ConflictException("Invitation is no longer pending"); if(decision==InvitationStatus.ACCEPTED){ if(!memberships.existsByGroupIdAndUserId(i.getGroup().getId(),i.getInvitee().getId())){ var m=new GroupMembership();m.setGroup(i.getGroup());m.setUser(i.getInvitee());m.setRole(GroupRole.MEMBER);memberships.save(m); } } i.setStatus(decision); return InvitationResponse.from(invitations.saveAndFlush(i)); }
    private GroupInvitation invitation(Long id){return invitations.findById(id).orElseThrow(()->new ResourceNotFoundException("Invitation not found"));}
    private RoommateGroup group(Long id){return groups.findById(id).orElseThrow(()->new ResourceNotFoundException("Group not found"));}
    private GroupMembership requireMember(Long id,String email){return memberships.findByGroupIdAndUserEmailIgnoreCase(id,email).orElseThrow(()->new AccessDeniedException("Access denied"));}
    private User requireOwner(RoommateGroup g,String email){if(!g.getOwner().getEmail().equalsIgnoreCase(email))throw new AccessDeniedException("Access denied");return g.getOwner();}
    private User user(String email){return users.findByEmailIgnoreCase(email).orElseThrow(()->new UsernameNotFoundException("User not found"));}
    private GroupResponse response(RoommateGroup g){return GroupResponse.from(g,memberships.findByGroupIdOrderByJoinedAtAsc(g.getId()).stream().map(GroupMemberResponse::from).toList());}
    private void validate(GroupRequest r){if(r.budgetMin()!=null&&r.budgetMax()!=null&&r.budgetMin().compareTo(r.budgetMax())>0)throw new BadRequestException("Budget maximum must be at least the minimum");}
    private void apply(RoommateGroup g,GroupRequest r){g.setName(r.name().trim());g.setDescription(clean(r.description()));g.setPreferredCity(clean(r.preferredCity()));g.setPreferredUniversity(clean(r.preferredUniversity()));g.setBudgetMin(r.budgetMin());g.setBudgetMax(r.budgetMax());g.setTargetMoveInDate(r.targetMoveInDate());g.setPreferredRoomType(r.preferredRoomType());}
    private String clean(String v){return v==null||v.trim().isEmpty()?null:v.trim();}
}
