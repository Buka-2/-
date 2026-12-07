package com.eb.service;

import com.eb.entity.Member;
import com.eb.repository.MemberRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Supporting use case Log In (REQ2), simplified: no lock-out after failed attempts. */
@Service
public class AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(MemberRepository memberRepository, PasswordEncoder passwordEncoder) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Member login(String email, String rawPassword) {
        Member member = memberRepository.findByEmail(email == null ? "" : email.trim()).orElse(null);
        if (member == null || rawPassword == null || !passwordEncoder.matches(rawPassword, member.getPasswordHash())) {
            throw new AuthException("帳號或密碼錯誤");
        }
        if (member.isSuspended()) {
            throw new AuthException("此帳號已被停權");
        }
        return member;
    }
}
