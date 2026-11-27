package com.padelhub.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Club profile of a player. The login (username, password, role) is in the linked AppUser.
 */
@Entity
@Table(name = "member")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Readable code shown on the member card, e.g. MEM-0001
    @Column(name = "member_code", nullable = false, unique = true, length = 20)
    private String memberCode;

    // unique = true makes it one-to-one: a user can have only one member profile.
    // The cascade saves the login together with the member, so registering a member is a single save.
    @OneToOne(optional = false, cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private AppUser user;

    @Column(length = 20)
    private String phone;

    @Column(name = "join_date", nullable = false)
    private LocalDate joinDate;

    @ManyToOne(optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private MembershipPlan plan;

    protected Member() {
    }

    public Member(String memberCode, AppUser user, String phone, LocalDate joinDate, MembershipPlan plan) {
        this.memberCode = memberCode;
        this.user = user;
        this.phone = phone;
        this.joinDate = joinDate;
        this.plan = plan;
    }

    public Long getId() {
        return id;
    }

    public String getMemberCode() {
        return memberCode;
    }

    public AppUser getUser() {
        return user;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDate getJoinDate() {
        return joinDate;
    }

    public MembershipPlan getPlan() {
        return plan;
    }

    public void setPlan(MembershipPlan plan) {
        this.plan = plan;
    }
}
