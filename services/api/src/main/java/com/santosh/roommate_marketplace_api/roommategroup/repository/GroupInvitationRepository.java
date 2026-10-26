package com.santosh.roommate_marketplace_api.roommategroup.repository;
import com.santosh.roommate_marketplace_api.roommategroup.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface GroupInvitationRepository extends JpaRepository<GroupInvitation, Long> {
    boolean existsByGroupIdAndInviteeIdAndStatus(Long groupId, Long inviteeId, InvitationStatus status);
    List<GroupInvitation> findByInviteeEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    List<GroupInvitation> findByGroupIdOrderByCreatedAtDesc(Long groupId);
}
