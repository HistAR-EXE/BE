package com.histar.be.organization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;

import com.histar.be.billing.service.BillingService;
import com.histar.be.common.exception.BusinessRuleException;
import com.histar.be.common.exception.ErrorCode;
import com.histar.be.organization.entity.Organization;
import com.histar.be.organization.entity.OrganizationMember;
import com.histar.be.organization.repository.OrganizationMemberRepository;
import com.histar.be.organization.repository.OrganizationRepository;
import com.histar.be.profile.entity.Profile;
import com.histar.be.profile.entity.UserRole;
import com.histar.be.profile.repository.ProfileRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrgMembershipServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private OrganizationMemberRepository organizationMemberRepository;

    @Mock
    private ProfileRepository profileRepository;

    @Mock
    private EntityManager entityManager;

    @Mock
    private OrganizationEntitlementService entitlements;

    @Mock
    private com.histar.be.billing.service.OrgPendingSeatLimitService pendingSeats;

    @InjectMocks
    private OrgMembershipService orgMembershipService;

    @Test
    void joinOrg_throwsWhenOrgAtMaxVerifiedAccounts() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization org = Organization.builder()
                .id(orgId)
                .inviteCode("ABC123")
                .status("ACTIVE")
                .maxVerifiedAccounts(2)
                .inviteCodeExpiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(organizationRepository.findByInviteCodeIgnoreCase("ABC123")).thenReturn(Optional.of(org));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(org));
        when(organizationMemberRepository.countByOrganizationId(orgId)).thenReturn(2L);
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId))
                .thenReturn(Optional.empty());
        when(profileRepository.findByIdForUpdate(userId))
                .thenReturn(Optional.of(Profile.builder().id(userId).role(UserRole.USER.name()).build()));

        assertThatThrownBy(() -> orgMembershipService.joinOrg(userId, "ABC123"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("giới hạn");
    }

    @Test
    void joinOrg_allowsExistingMemberToRejoin() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization org = Organization.builder()
                .id(orgId)
                .name("Test School")
                .inviteCode("ABC123")
                .status("ACTIVE")
                .maxVerifiedAccounts(1)
                .inviteCodeExpiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(organizationRepository.findByInviteCodeIgnoreCase("ABC123")).thenReturn(Optional.of(org));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(org));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId))
                .thenReturn(Optional.of(OrganizationMember.builder()
                        .organizationId(orgId)
                        .userId(userId)
                        .orgRole("student")
                        .build()));
        when(profileRepository.findByIdForUpdate(userId))
                .thenReturn(Optional.of(Profile.builder()
                        .id(userId)
                        .orgId(orgId)
                        .role(UserRole.ORG_MEMBER.name())
                        .build()));
        when(organizationMemberRepository.save(any(OrganizationMember.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(profileRepository.save(any(Profile.class))).thenAnswer(inv -> inv.getArgument(0));

        orgMembershipService.joinOrg(userId, "ABC123");
    }

    @Test
    void joinOrg_rejectsWhenOrgTrialExpired() {
        // Mockito stubs only — isolated org id, no shared DB / no cross-test leak
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization org = Organization.builder()
                .id(orgId)
                .inviteCode("EXP999")
                .status(BillingService.ORG_STATUS_TRIAL_EXPIRED)
                .inviteCodeExpiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(organizationRepository.findByInviteCodeIgnoreCase("EXP999")).thenReturn(Optional.of(org));

        assertThatThrownBy(() -> orgMembershipService.joinOrg(userId, "EXP999"))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> {
                    BusinessRuleException bre = (BusinessRuleException) ex;
                    assertThat(bre.getErrorCode()).isEqualTo(ErrorCode.BUSINESS_RULE);
                    assertThat(bre.getMessage()).contains("Tổ chức đã hết hạn");
                });
    }

    @Test
    void joinOrg_rejectsWhenOrgExpired() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization org = Organization.builder()
                .id(orgId)
                .inviteCode("END888")
                .status(BillingService.ORG_STATUS_EXPIRED)
                .inviteCodeExpiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(organizationRepository.findByInviteCodeIgnoreCase("END888")).thenReturn(Optional.of(org));

        assertThatThrownBy(() -> orgMembershipService.joinOrg(userId, "END888"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("nâng cấp");
    }

    @Test
    void enrollLocksAndRefreshesProfileBeforeDestinationOrganization() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Profile profile = Profile.builder().id(userId).role("USER").tier("PREMIUM").build();
        Organization org = Organization.builder().id(orgId).name("School").status("ACTIVE").planType("MICRO").build();
        when(profileRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(profile));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(org));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.empty());
        when(organizationMemberRepository.save(any(OrganizationMember.class))).thenAnswer(inv -> inv.getArgument(0));

        when(pendingSeats.pendingLimit(orgId)).thenReturn(null);
        orgMembershipService.enrollUserInOrganization(userId, orgId);

        var ordered = inOrder(profileRepository, entityManager, organizationRepository);
        ordered.verify(entityManager).flush();
        ordered.verify(profileRepository).findByIdForUpdate(userId);
        ordered.verify(entityManager).refresh(profile, LockModeType.PESSIMISTIC_WRITE);
        ordered.verify(organizationRepository).findByIdForUpdate(orgId);
        ordered.verify(entityManager).refresh(org, LockModeType.PESSIMISTIC_WRITE);
        assertThat(profile.getTier()).isEqualTo("PREMIUM");
    }

    @Test
    void adminRemovalClearsMembershipAndOrgRoleButKeepsAccount() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Profile profile = Profile.builder().id(userId).orgId(orgId).role("TEACHER").orgSubscription("STANDARD").tier("PREMIUM").build();
        OrganizationMember member = OrganizationMember.builder().userId(userId).organizationId(orgId).orgRole("teacher").build();
        when(profileRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(profile));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(Organization.builder().id(orgId).status("INACTIVE").build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(member));

        assertThat(orgMembershipService.removeMemberAsAdmin(orgId, userId)).isEqualTo("teacher");

        verify(organizationMemberRepository).delete(member);
        assertThat(profile.getOrgId()).isNull();
        assertThat(profile.getOrgSubscription()).isEqualTo("NONE");
        assertThat(profile.getRole()).isEqualTo("USER");
        assertThat(profile.getTier()).isEqualTo("PREMIUM");
        verify(profileRepository).save(profile);
    }

    @Test
    void adminRemovalRefusesOwnerAndPlatformAdmin() {
        UUID orgId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(Organization.builder().id(orgId).status("ACTIVE").build()));
        when(profileRepository.findByIdForUpdate(ownerId)).thenReturn(Optional.of(Profile.builder().id(ownerId).orgId(orgId).role("TEACHER").build()));
        when(profileRepository.findByIdForUpdate(adminId)).thenReturn(Optional.of(Profile.builder().id(adminId).orgId(orgId).role("ADMIN").build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, ownerId))
                .thenReturn(Optional.of(OrganizationMember.builder().userId(ownerId).organizationId(orgId).orgRole("owner").build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, adminId))
                .thenReturn(Optional.of(OrganizationMember.builder().userId(adminId).organizationId(orgId).orgRole("admin").build()));

        assertThatThrownBy(() -> orgMembershipService.removeMemberAsAdmin(orgId, ownerId))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("chủ tổ chức");
        assertThatThrownBy(() -> orgMembershipService.removeMemberAsAdmin(orgId, adminId))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("quản trị nền tảng");
        verify(organizationMemberRepository, never()).delete(any(OrganizationMember.class));
    }

    @Test
    void adminRemovalRejectsNonMember() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(profileRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(Profile.builder().id(userId).role("USER").build()));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(Organization.builder().id(orgId).status("ACTIVE").build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orgMembershipService.removeMemberAsAdmin(orgId, userId))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("không thuộc tổ chức");
    }

    @Test
    void leavePreservesPurchasedPersonalPremium() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Profile profile = Profile.builder().id(userId).orgId(orgId).role("ORG_MEMBER").tier("PREMIUM").build();
        Organization org = Organization.builder().id(orgId).status("ACTIVE").build();
        OrganizationMember member = OrganizationMember.builder().userId(userId).organizationId(orgId).orgRole("student").build();
        when(profileRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(profile));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(org));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(member));

        orgMembershipService.leaveOrg(userId, true);

        verify(entityManager).refresh(profile, LockModeType.PESSIMISTIC_WRITE);
        assertThat(profile.getOrgId()).isNull();
        assertThat(profile.getOrgSubscription()).isEqualTo("NONE");
        assertThat(profile.getTier()).isEqualTo("PREMIUM");
        verify(organizationMemberRepository).delete(member);
    }

    @Test
    void ownerCannotLeaveOrganizationWithoutTransferringOwnership() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Profile profile = Profile.builder().id(userId).orgId(orgId).role("TEACHER").build();
        when(profileRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(profile));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(Organization.builder().id(orgId).build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(
                OrganizationMember.builder().userId(userId).organizationId(orgId).orgRole("owner").build()));

        assertThatThrownBy(() -> orgMembershipService.leaveOrg(userId, true))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("chuyển quyền");
        verify(organizationMemberRepository, never()).delete(any());
    }

    @Test
    void removeStudentPreservesPurchasedPersonalPremium() {
        UUID orgId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        Profile teacher = Profile.builder().id(teacherId).orgId(orgId).role("TEACHER").build();
        Profile student = Profile.builder().id(studentId).orgId(orgId).role("ORG_MEMBER").tier("PREMIUM").build();
        OrganizationMember studentMember = OrganizationMember.builder().organizationId(orgId).userId(studentId).orgRole("student").build();
        when(profileRepository.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(profileRepository.findByIdForUpdate(studentId)).thenReturn(Optional.of(student));
        when(organizationRepository.findByIdForUpdate(orgId)).thenReturn(Optional.of(Organization.builder().id(orgId).build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, teacherId)).thenReturn(Optional.of(
                OrganizationMember.builder().organizationId(orgId).userId(teacherId).orgRole("owner").build()));
        when(organizationMemberRepository.findByOrganizationIdAndUserId(orgId, studentId)).thenReturn(Optional.of(studentMember));

        orgMembershipService.removeMember(teacherId, studentId);

        verify(entityManager).refresh(student, LockModeType.PESSIMISTIC_WRITE);
        assertThat(student.getTier()).isEqualTo("PREMIUM");
        assertThat(student.getOrgId()).isNull();
        assertThat(student.getRole()).isEqualTo("USER");
    }
}
