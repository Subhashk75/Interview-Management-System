package com.ims.backend.modules.auth.security;

import com.ims.backend.modules.users.entity.User;
import com.ims.backend.modules.users.repository.UserApprovalRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;
    private final UserApprovalRepository userApprovalRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        User user = userRepository.findByEmailOrUsername(identifier.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("User not found with username or email: " + identifier));
        return new UserPrincipal(user, isApproved(user));
    }

    public UserDetails loadUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
        return new UserPrincipal(user, isApproved(user));
    }

    private boolean isApproved(User user) {
        return userApprovalRepository.findByUser_Id(user.getId())
                .map(approval -> "APPROVED".equalsIgnoreCase(approval.getStatus()))
                .orElse(true);
    }
}
