package com.example.demo.security;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        if (identifier == null || identifier.isBlank()) {
            throw new UsernameNotFoundException("Username, full name, or email cannot be blank");
        }
        String clean = identifier.trim();

        // Direct match strictly by unique email or username (no ambiguous full-name collision lookup)
        Optional<User> userOpt = userRepository.findByEmail(clean.toLowerCase())
                .or(() -> userRepository.findByEmail(clean))
                .or(() -> userRepository.findByUsername(clean.toLowerCase()))
                .or(() -> userRepository.findByUsername(clean));

        if (userOpt.isPresent()) {
            return UserPrincipal.create(userOpt.get());
        }

        throw new UsernameNotFoundException("User not found with username or email: " + identifier);
    }

    @Transactional(readOnly = true)
    public UserDetails loadUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
        return UserPrincipal.create(user);
    }
}
