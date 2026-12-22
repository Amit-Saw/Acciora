package com.acciora.auth.application;

import com.acciora.auth.api.dto.LoginRequest;
import com.acciora.auth.api.dto.LoginResponse;
import com.acciora.auth.api.dto.MeResponse;
import com.acciora.auth.api.dto.RegisterRequest;
import com.acciora.auth.api.dto.RegisterResponse;
import com.acciora.auth.api.dto.UserSummary;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.EmailAlreadyExistsException;
import com.acciora.shared.error.ForbiddenOperationException;
import com.acciora.shared.error.InvalidCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final CustomerRepository customerRepository;
	private final RestaurantRepository restaurantRepository;
	private final RiderRepository riderRepository;
	private final PasswordEncoder passwordEncoder;
	private final TokenService tokenService;

	public AuthService(UserRepository userRepository, CustomerRepository customerRepository,
			RestaurantRepository restaurantRepository, RiderRepository riderRepository,
			PasswordEncoder passwordEncoder, TokenService tokenService) {
		this.userRepository = userRepository;
		this.customerRepository = customerRepository;
		this.restaurantRepository = restaurantRepository;
		this.riderRepository = riderRepository;
		this.passwordEncoder = passwordEncoder;
		this.tokenService = tokenService;
	}

	@Transactional
	public RegisterResponse register(RegisterRequest request) {
		if (request.role() != null && request.role() != Role.CUSTOMER) {
			throw new ForbiddenOperationException("Public registration is limited to customers.");
		}

		String email = User.normalizeEmail(request.email());
		if (userRepository.findByEmail(email).isPresent()) {
			throw new EmailAlreadyExistsException();
		}

		User user = userRepository.save(
				new User(email, passwordEncoder.encode(request.password()), Role.CUSTOMER, true));
		Customer customer = customerRepository.save(new Customer(user, request.displayName()));

		return new RegisterResponse(user.getId(), customer.getId(), user.getEmail(),
				customer.getDisplayName(), user.getRole());
	}

	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		String email = User.normalizeEmail(request.email());
		User user = userRepository.findByEmail(email).orElseThrow(InvalidCredentialsException::new);

		if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new InvalidCredentialsException();
		}

		ActorIdentity actor = resolveActor(user);
		String token = tokenService.issue(user, actor.id());

		return new LoginResponse(token, "Bearer", tokenService.expirationSeconds(),
				new UserSummary(user.getId(), actor.id(), actor.displayName(), user.getRole()));
	}

	@Transactional(readOnly = true)
	public MeResponse currentUser(Jwt jwt) {
		UUID userId = UUID.fromString(jwt.getSubject());
		User user = userRepository.findById(userId).orElseThrow(InvalidCredentialsException::new);
		ActorIdentity actor = resolveActor(user);

		return new MeResponse(user.getId(), actor.id(), user.getEmail(), actor.displayName(),
				user.getRole(), user.isEnabled());
	}

	private ActorIdentity resolveActor(User user) {
		return switch (user.getRole()) {
			case CUSTOMER -> customerRepository.findByUserId(user.getId())
					.map(customer -> new ActorIdentity(customer.getId(), customer.getDisplayName()))
					.orElseThrow(() -> missingProfile(user));
			case RESTAURANT -> restaurantRepository.findByUserId(user.getId())
					.map(restaurant -> new ActorIdentity(restaurant.getId(), restaurant.getName()))
					.orElseThrow(() -> missingProfile(user));
			case RIDER -> riderRepository.findByUserId(user.getId())
					.map(rider -> new ActorIdentity(rider.getId(), rider.getDisplayName()))
					.orElseThrow(() -> missingProfile(user));
			case ADMIN -> new ActorIdentity(user.getId(), user.getEmail());
		};
	}

	private IllegalStateException missingProfile(User user) {
		return new IllegalStateException(
				"Actor profile is missing for authenticated user " + user.getId());
	}

	private record ActorIdentity(UUID id, String displayName) {
	}

}
