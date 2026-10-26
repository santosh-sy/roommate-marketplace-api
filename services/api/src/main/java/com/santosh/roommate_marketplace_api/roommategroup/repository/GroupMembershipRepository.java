package com.santosh.roommate_marketplace_api.roommategroup.repository;
import com.santosh.roommate_marketplace_api.roommategroup.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface GroupMembershipRepository extends JpaRepository<GroupMembership, Long> {
    List<GroupMembership> findByUserEmailIgnoreCaseOrderByJoinedAtDesc(String email);
    List<GroupMembership> findByGroupIdOrderByJoinedAtAsc(Long groupId);
    Optional<GroupMembership> findByGroupIdAndUserEmailIgnoreCase(Long groupId, String email);
    Optional<GroupMembership> findByGroupIdAndUserId(Long groupId, Long userId);
    boolean existsByGroupIdAndUserId(Long groupId, Long userId);
}
