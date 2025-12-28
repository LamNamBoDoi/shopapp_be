package com.example.shopapp.services.User;

import com.example.shopapp.components.JwtTokenUtils;
import com.example.shopapp.components.TranslateMessages;
import com.example.shopapp.dtos.RefreshTokenDTO;
import com.example.shopapp.dtos.UpdateUserDTO;
import com.example.shopapp.dtos.UserDTO;
import com.example.shopapp.exceptions.DataNotFoundException;
import com.example.shopapp.exceptions.PermissionDenyException;
import com.example.shopapp.models.Role;
import com.example.shopapp.models.Token;
import com.example.shopapp.models.User;
import com.example.shopapp.repositories.RoleRepository;
import com.example.shopapp.repositories.TokenRepository;
import com.example.shopapp.repositories.UserRepository;
import com.example.shopapp.response.LoginResponse;
import com.example.shopapp.services.Email.EmailService;
import com.example.shopapp.services.FileStorageService.FileStorageService;
import com.example.shopapp.services.Token.TokenService;
import com.example.shopapp.utils.MessageKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.example.shopapp.services.security.LoginAttemptService;
import com.example.shopapp.services.security.SecurityAuditService;
import com.example.shopapp.services.security.InputValidationService;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService extends TranslateMessages implements IUserService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenRepository tokenRepository;
    private final JwtTokenUtils jwtTokenUtils;
    private final TokenService refreshTokenService;
    private final AuthenticationManager authenticationManager;
    private final FileStorageService fileStorageService;
    private final EmailService emailService;
    private final LoginAttemptService loginAttemptService;
    private final SecurityAuditService securityAuditService;
    private final InputValidationService inputValidationService;

    @Override
    public User createUser(UserDTO userDTO) throws Exception {
        // ✅ VALIDATE INPUT
        if ((userDTO.getEmail() == null || userDTO.getEmail().isEmpty())
                && (userDTO.getPhoneNumber() == null || userDTO.getPhoneNumber().isEmpty())) {
            throw new DataNotFoundException("Email hoặc số điện thoại là bắt buộc");
        }

        // Validate email format
        if (userDTO.getEmail() != null && !userDTO.getEmail().isEmpty()) {
            if (!inputValidationService.isValidEmail(userDTO.getEmail())) {
                throw new IllegalArgumentException("Email không hợp lệ");
            }
        }

        // Validate phone number format
        if (userDTO.getPhoneNumber() != null && !userDTO.getPhoneNumber().isEmpty()) {
            if (!inputValidationService.isValidPhoneNumber(userDTO.getPhoneNumber())) {
                throw new IllegalArgumentException("Số điện thoại không hợp lệ");
            }
        }

        // ✅ ĐƠN GIẢN HÓA: Chỉ kiểm tra độ dài tối thiểu
        // Không yêu cầu chữ cái và số nữa
        if (userDTO.getPassword() == null || userDTO.getPassword().length() < 8) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất 8 ký tự");
        }

        // // Validate password strength
        // if (!inputValidationService.isStrongPassword(userDTO.getPassword())) {
        // throw new IllegalArgumentException("Mật khẩu phải có ít nhất 8 ký tự, bao gồm
        // chữ cái và số");
        // }

        // Kiểm tra email đã tồn tại
        if (userDTO.getEmail() != null) {
            Optional<User> existingUser = userRepository.findByEmail(userDTO.getEmail());
            if (existingUser.isPresent()) {
                User user = existingUser.get();
                // Nếu email đã verify → Không cho đăng ký lại
                if (user.isEmailVerified() || user.isActive()) {
                    throw new DataIntegrityViolationException("Email đã được sử dụng");
                }
                // Nếu chưa verify → Cho phép đăng ký lại, gửi OTP mới
                // Cập nhật thông tin user
                user.setFullName(userDTO.getFullName());
                user.setPassword(passwordEncoder.encode(userDTO.getPassword()));
                user.setAddress(userDTO.getAddress());
                user.setDateOfBirth(userDTO.getDateOfBirth());

                // Tạo OTP mới
                int randomOtp = (int) ((Math.random() * 900000) + 100000);
                String otp = String.valueOf(randomOtp);
                user.setVerificationToken(otp);
                user.setVerificationTokenExpiry(LocalDateTime.now().plusMinutes(10));

                User savedUser = userRepository.save(user);
                emailService.sendVerificationEmail(savedUser, otp);
                return savedUser;
            }
        }

        // Kiểm tra phone đã tồn tại
        if (userDTO.getPhoneNumber() != null && userRepository.existsByPhoneNumber(userDTO.getPhoneNumber())) {
            throw new DataIntegrityViolationException("Số điện thoại đã tồn tại");
        }

        Role role = roleRepository.findById(userDTO.getRoleId())
                .orElseThrow(() -> new DataNotFoundException("Role not found"));
        if (role.getName().toUpperCase().equals(Role.ADMIN)) {
            throw new PermissionDenyException("You cannot register an admin account");
        }
        String thumbnail = null;
        if (userDTO.getThumbnail() != null && !userDTO.getThumbnail().isEmpty()) {
            thumbnail = fileStorageService.storeFile(userDTO.getThumbnail());
        }
        // convert userdto sang user
        User newUser = User.builder()
                .fullName(userDTO.getFullName())
                .phoneNumber(userDTO.getPhoneNumber())
                .email(userDTO.getEmail())
                .address(userDTO.getAddress())
                .thumbnail(thumbnail)
                .password(passwordEncoder.encode(userDTO.getPassword()))
                .dateOfBirth(userDTO.getDateOfBirth())
                .emailVerified(false)
                .active(false) // Chưa active cho đến khi verify email
                .build();

        newUser.setRole(role);
        // Kiểm tra nếu có accountId, không yêu cầu password
        if (newUser.getEmail() != null) {
            // String verificationToken = UUID.randomUUID().toString();
            // newUser.setVerificationToken(verificationToken);
            // newUser.setVerificationTokenExpiry(LocalDateTime.now().plusHours(24));
            int randomOtp = (int) ((Math.random() * 900000) + 100000);
            String otp = String.valueOf(randomOtp);

            newUser.setVerificationToken(otp);
            newUser.setVerificationTokenExpiry(LocalDateTime.now().plusMinutes(10));
            User savedUser = userRepository.save(newUser);
            emailService.sendVerificationEmail(newUser, otp);
            // emailService.sendVerificationEmail(savedUser, verificationToken);
            return savedUser;
        }
        newUser.setActive(true);
        return userRepository.save(newUser);
    }

    @Override
    public String login(String identifier, String password) throws Exception {
        // 1. Kiểm tra xem tài khoản có đang bị khóa (Brute Force Protection)
        if (loginAttemptService.isBlocked(identifier)) {
            long waitTime = loginAttemptService.getLockoutTimeRemaining(identifier);
            securityAuditService.logAccountLockout(identifier, 5, waitTime);
            throw new BadCredentialsException("Tài khoản đang bị tạm khóa. Vui lòng thử lại sau " + waitTime + " phút");
        }

        Optional<User> optionalUser = userRepository.findByEmail(identifier);
        if (optionalUser.isEmpty()) {
            optionalUser = userRepository.findByPhoneNumber(identifier);
        }

        if (optionalUser.isEmpty()) {
            loginAttemptService.loginFailed(identifier);
            securityAuditService.logLoginAttempt(identifier, false, "unknown");
            throw new DataNotFoundException("Thông tin đăng nhập không chính xác");
        }

        User existingUser = optionalUser.get();

        // 2. Kiểm tra account có active không
        if (!existingUser.isActive()) {
            // Kiểm tra xem có phải chưa verify email không
            if (existingUser.getEmail() != null && !existingUser.isEmailVerified()) {
                throw new BadCredentialsException(
                        "Tài khoản chưa được xác thực. Vui lòng kiểm tra email để lấy mã OTP");
            }
            throw new BadCredentialsException("Tài khoản đã bị khóa hoặc chưa được kích hoạt");
        }

        // 3. Kiểm tra mật khẩu
        if (existingUser.getFacebookAccountId() == 0 && existingUser.getGoogleAccountId() == 0) {
            if (!passwordEncoder.matches(password, existingUser.getPassword())) {
                loginAttemptService.loginFailed(identifier);
                securityAuditService.logLoginAttempt(identifier, false, "client-ip");
                int remaining = loginAttemptService.getRemainingAttempts(identifier);
                throw new BadCredentialsException("Mật khẩu không đúng. Bạn còn " + remaining + " lần thử");
            }
        }

        // 4. Đăng nhập thành công
        loginAttemptService.loginSucceeded(identifier);
        securityAuditService.logLoginAttempt(identifier, true, "client-ip");

        // authenticate with java spring security
        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                identifier, password,
                existingUser.getAuthorities());
        authenticationManager.authenticate(authenticationToken);
        return jwtTokenUtils.generateToken(existingUser);
    }

    @Override
    public User getUserDetailsFromToken(String token) throws Exception {
        if (jwtTokenUtils.isTokenExpired(token)) {
            throw new Exception(translate(MessageKeys.TOKEN_EXPIRATION_TIME));
        }

        // Extract subject từ token (có thể là email hoặc phoneNumber)
        String identifier = jwtTokenUtils.extractSubject(token);

        // Tìm user theo email trước, nếu không có thì tìm theo phone
        Optional<User> optionalUser = userRepository.findByEmail(identifier);
        if (optionalUser.isEmpty()) {
            optionalUser = userRepository.findByPhoneNumber(identifier);
        }

        if (optionalUser.isPresent()) {
            return optionalUser.get();
        } else {
            throw new DataNotFoundException(translate(MessageKeys.USER_NOT_FOUND));
        }
    }

    @Override
    public User updateUser(Long userId, UpdateUserDTO updateUserDTO) throws Exception {
        User existingUser = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFoundException(translate(MessageKeys.USER_NOT_FOUND)));

        String phoneNumber = updateUserDTO.getPhoneNumber();
        if (phoneNumber != null && !phoneNumber.isEmpty()
                && !phoneNumber.equals(existingUser.getPhoneNumber())
                && userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new DataIntegrityViolationException("Số điện thoại đã tồn tại");
        }

        if (updateUserDTO.getFullName() != null) {
            existingUser.setFullName(updateUserDTO.getFullName());
        }
        if (updateUserDTO.getPhoneNumber() != null) {
            existingUser.setPhoneNumber(updateUserDTO.getPhoneNumber());
        }
        if (updateUserDTO.getAddress() != null) {
            existingUser.setAddress(updateUserDTO.getAddress());
        }
        if (updateUserDTO.getDateOfBirth() != null) {
            existingUser.setDateOfBirth(updateUserDTO.getDateOfBirth());
        }
        if (updateUserDTO.getFacebookAccountId() > 0) {
            existingUser.setFacebookAccountId(updateUserDTO.getFacebookAccountId());
        }
        if (updateUserDTO.getGoogleAccountId() > 0) {
            existingUser.setGoogleAccountId(updateUserDTO.getGoogleAccountId());
        }
        // cập nhật mật khẩu
        if (updateUserDTO.getPassword() != null && !updateUserDTO.getPassword().isEmpty()) {
            String newPassword = passwordEncoder.encode(updateUserDTO.getPassword());
            existingUser.setPassword(newPassword);
        }
        if (updateUserDTO.getThumbnail() != null && !updateUserDTO.getThumbnail().isEmpty()) {
            fileStorageService.deleteFile(existingUser.getThumbnail());
            String thumbnailUrl = fileStorageService.storeFile(updateUserDTO.getThumbnail());
            existingUser.setThumbnail(thumbnailUrl);
        }
        return userRepository.save(existingUser);
    }

    @Override
    public Page<User> findAllUsers(String keyword, Pageable pageable) {
        return userRepository.findAll(keyword, pageable);
    }

    // dùng refresh_token để tạo lại token mới
    @Override
    public LoginResponse refreshToken(RefreshTokenDTO refreshTokenDTO)
            throws DataNotFoundException, PermissionDenyException {
        Token token = refreshTokenService.verifyRefreshToken(refreshTokenDTO.getRefreshToken());

        // kiểm tra refreshToken còn hạn không
        if (token.getRefreshExpirationTime().isBefore(Instant.now())) {
            throw new PermissionDenyException(translate(MessageKeys.APP_PERMISSION_DENY_EXCEPTION));
        }

        // Tạo refresh token MỚI (best practice)
        String newRefreshToken = UUID.randomUUID().toString();
        token.setRefreshToken(newRefreshToken);
        // Reset thời gian hết hạn của refresh token (30 ngày từ bây giờ)
        token.setRefreshExpirationTime(Instant.now().plusSeconds(2592000)); // 30 days
        tokenRepository.save(token);

        // Tạo access token mới
        return LoginResponse.builder()
                .token(jwtTokenUtils.generateToken(token.getUser()))
                .refreshToken(newRefreshToken) // ✅ Trả về refresh token MỚI
                .build();
    }

    @Override
    public void resetPassword(Long userId, String newPassword) throws Exception {
        User user = userRepository.findById(userId).orElseThrow(
                () -> new DataNotFoundException(translate(MessageKeys.USER_NOT_FOUND)));

        String encodedPassword = passwordEncoder.encode(newPassword);
        user.setPassword(encodedPassword);
        userRepository.save(user);

        // reset token
        List<Token> tokens = tokenRepository.findByUser(user);
        tokenRepository.deleteAll(tokens);
    }

    @Override
    public void blockOrEnable(Long userId, Boolean active) throws DataNotFoundException {
        User user = userRepository.findById(userId).orElseThrow(
                () -> new DataNotFoundException(translate(MessageKeys.USER_NOT_FOUND)));
        user.setActive(active);
        userRepository.save(user);
    }

    @Override
    public List<User> findAllUsersNoPage() {
        return userRepository.findAll();
    }

    @Override
    public void verifyEmail(String token) throws Exception {
        User user = userRepository.findByVerificationToken(token)
                .orElseThrow(() -> new DataNotFoundException("Token không hợp lệ"));

        if (user.getVerificationTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new Exception("Token đã hết hạn");
        }

        user.setEmailVerified(true);
        user.setActive(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiry(null);

        userRepository.save(user);
    }

    @Override
    public void resendVerificationEmail(String email) throws Exception {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new DataNotFoundException("Email không tồn tại"));

        if (user.isEmailVerified()) {
            throw new Exception("Email đã được xác thực");
        }

        String newToken = UUID.randomUUID().toString();
        user.setVerificationToken(newToken);
        user.setVerificationTokenExpiry(LocalDateTime.now().plusHours(24));
        userRepository.save(user);

        emailService.sendVerificationEmail(user, newToken);
    }

    @Override
    public void verifyUserByOtp(String email, String otp) throws Exception {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new DataNotFoundException("User not found"));

        // Kiểm tra khớp mã OTP
        if (!user.getVerificationToken().equals(otp)) {
            throw new Exception("Mã OTP không chính xác");
        }

        if (user.getVerificationTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new Exception("Token đã hết hạn");
        }

        user.setEmailVerified(true);
        user.setActive(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiry(null);

        userRepository.save(user);
    }

    @Override
    public boolean verifyPassword(Long userId, String password) {
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) {
                return false;
            }
            return passwordEncoder.matches(password, user.getPassword());
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void updatePassword(Long userId, String newPassword) throws Exception {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFoundException("User not found"));

        String encodedPassword = passwordEncoder.encode(newPassword);
        user.setPassword(encodedPassword);
        userRepository.save(user);
    }
}
