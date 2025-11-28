package com.skylinkapplication.skylinkairlinereservationsystem.service;

import com.skylinkapplication.skylinkairlinereservationsystem.dto.UserDTO;
import com.skylinkapplication.skylinkairlinereservationsystem.model.Role;
import com.skylinkapplication.skylinkairlinereservationsystem.model.User;
import com.skylinkapplication.skylinkairlinereservationsystem.repository.UserRepository;
import com.skylinkapplication.skylinkairlinereservationsystem.singleton.AuditLogger;
import com.skylinkapplication.skylinkairlinereservationsystem.singleton.NotificationService;
import com.skylinkapplication.skylinkairlinereservationsystem.singleton.NotificationService.Notification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuthService {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private final NotificationService notificationService = NotificationService.getInstance();
	private final AuditLogger auditLogger = AuditLogger.getInstance();

	@Transactional
	public UserDTO registerUser(UserDTO userDTO) {
		if (userRepository.findByUsername(userDTO.getUsername()).isPresent()) {
			throw new RuntimeException("Username already exists");
		}
		if (userRepository.findByEmail(userDTO.getEmail()).isPresent()) {
			throw new RuntimeException("Email already exists");
		}

		User user = new User();
		user.setUsername(userDTO.getUsername());
		user.setPassword(passwordEncoder.encode(userDTO.getPassword()));
		user.setEmail(userDTO.getEmail());
		user.setPhonenumber(userDTO.getPhonenumber());
		user.setAddress(userDTO.getAddress());
		user.setRole(Role.valueOf(userDTO.getRole()));

		User savedUser = userRepository.save(user);

		auditLogger.logAction(
				savedUser.getId().toString(),
				"USER_REGISTRATION",
				"User",
				"New user registered: " + savedUser.getUsername() + " with role: " + savedUser.getRole()
		);

		Notification emailNotification = new Notification(
				"EMAIL",
				savedUser.getEmail(),
				"Welcome to SkyLink Airline Reservation System",
				String.format("Dear %s,\n\nWelcome to SkyLink! Your account has been successfully created.\n\nUsername: %s\nRole: %s\n\nThank you for choosing SkyLink Airlines.",
						savedUser.getUsername(), savedUser.getUsername(), savedUser.getRole())
		);
		notificationService.addNotification(emailNotification);

		if (savedUser.getPhonenumber() != null && !savedUser.getPhonenumber().isEmpty()) {
			Notification smsNotification = new Notification(
					"SMS",
					savedUser.getPhonenumber(),
					"Account Created",
					String.format("Welcome %s! Your SkyLink account is ready. Login at skylink.com", savedUser.getUsername())
			);
			notificationService.addNotification(smsNotification);
		}

		Notification inAppNotification = new Notification(
				"IN_APP",
				savedUser.getUsername(),
				"Account Setup Complete",
				"Your profile has been created. Complete your profile settings to get started!"
		);
		notificationService.addNotification(inAppNotification);

		return convertToDTO(savedUser);
	}

	private UserDTO convertToDTO(User user) {
		UserDTO dto = new UserDTO();
		dto.setId(user.getId());
		dto.setUsername(user.getUsername());
		dto.setEmail(user.getEmail());
		dto.setPhonenumber(user.getPhonenumber());
		dto.setAddress(user.getAddress());
		dto.setRole(user.getRole().name());
		return dto;
	}

	@Transactional
	public User createUser(User user) {
		if (userRepository.findByUsername(user.getUsername()).isPresent()) {
			throw new RuntimeException("Username '" + user.getUsername() + "' already exists!");
		}

		if (userRepository.findByEmail(user.getEmail()).isPresent()) {
			throw new RuntimeException("Email '" + user.getEmail() + "' is already registered!");
		}

		user.setPassword(passwordEncoder.encode(user.getPassword()));

		User createdUser = userRepository.save(user);

		AuditLogger.getInstance().logAction(
				user.getId().toString(),
				"USER_REGISTRATION",
				"User-" + user.getUsername(),
				"New user registered"
		);

		return createdUser;
	}

	@Transactional
	public User updateUser(Long id, User updatedUser) {
		User user = userRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("User not found"));

		if (!user.getUsername().equals(updatedUser.getUsername())) {
			if (userRepository.findByUsername(updatedUser.getUsername()).isPresent()) {
				throw new RuntimeException("Username '" + updatedUser.getUsername() + "' is already taken");
			}
		}

		if (!user.getEmail().equals(updatedUser.getEmail())) {
			if (userRepository.findByEmail(updatedUser.getEmail()).isPresent()) {
				throw new RuntimeException("Email '" + updatedUser.getEmail() + "' is already registered");
			}
		}

		user.setUsername(updatedUser.getUsername());
		user.setEmail(updatedUser.getEmail());
		user.setPhonenumber(updatedUser.getPhonenumber());
		user.setAddress(updatedUser.getAddress());
		user.setRole(updatedUser.getRole());

		if (updatedUser.getPassword() != null && !updatedUser.getPassword().trim().isEmpty()) {
			if (!updatedUser.getPassword().startsWith("$2a$") &&
					!updatedUser.getPassword().startsWith("$2b$") &&
					!updatedUser.getPassword().startsWith("$2y$")) {
				user.setPassword(passwordEncoder.encode(updatedUser.getPassword()));
			}
		}

		return userRepository.save(user);
	}

	public User getUserById(Long id) {
		return userRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("User not found with ID: " + id));
	}

	public User getUserByUsername(String username) {
		return userRepository.findByUsername(username)
				.orElseThrow(() -> new RuntimeException("User not found with username: " + username));
	}

	public List<User> getAllUsers() {
		return userRepository.findAll();
	}

	@Transactional
	public void deleteUser(Long id) {
		User user = userRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("User not found"));
		userRepository.delete(user);
	}

	public User login(String username, String password) {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new RuntimeException("Invalid username or password"));

		if (passwordEncoder.matches(password, user.getPassword())) {
			return user;
		}
		throw new RuntimeException("Invalid username or password");
	}

	@Transactional
	public void resetPassword(String email, String newPassword) {
		User user = userRepository.findByEmail(email)
				.orElseThrow(() -> new RuntimeException("Email not found"));

		user.setPassword(passwordEncoder.encode(newPassword));
		userRepository.save(user);
	}

	public boolean isAuthorized(User user, String requiredRole) {
		return user != null && user.getRole().name().equals(requiredRole);
	}
}