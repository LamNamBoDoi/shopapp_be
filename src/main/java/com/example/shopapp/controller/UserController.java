package com.example.shopapp.controller;

import com.example.shopapp.components.TranslateMessages;
import com.example.shopapp.dtos.*;
import com.example.shopapp.models.Token;
import com.example.shopapp.models.User;
import com.example.shopapp.response.ApiResponse;
import com.example.shopapp.response.LoginResponse;
import com.example.shopapp.response.UserResponse;
import com.example.shopapp.response.user.UserRegisterResponse;
import com.example.shopapp.services.Token.TokenService;
import com.example.shopapp.services.User.IUserService;
import com.example.shopapp.utils.MessageKeys;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;

import javax.print.attribute.standard.Media;
import java.util.List;

@RestController
@RequestMapping("${api.prefix}/users")
@RequiredArgsConstructor
public class UserController extends TranslateMessages {
        private final IUserService userService;
        private final TokenService tokenService;

        @PostMapping("/register")
        @Transactional
        public ResponseEntity<ApiResponse<?>> createUser(
                        @Valid @RequestBody UserDTO userDTO,
                        BindingResult bindingResult, HttpServletRequest request) {
                try {
                        if (bindingResult.hasErrors()) {
                                List<String> errorMessages = bindingResult.getFieldErrors()
                                                .stream()
                                                .map(FieldError::getDefaultMessage)
                                                .toList();
                                return ResponseEntity.badRequest().body(
                                                ApiResponse.builder()
                                                                .message(translate(MessageKeys.ERROR_MESSAGE))
                                                                .errors(errorMessages.stream().map(this::translate)
                                                                                .toList())
                                                                .build());
                        }
                        if (!userDTO.getPassword().equals(userDTO.getRetypePassword())) {
                                return ResponseEntity.badRequest().body(ApiResponse.builder()
                                                .message(translate(MessageKeys.ERROR_MESSAGE))
                                                .error(translate(MessageKeys.PASSWORD_NOT_MATCH)).build());
                        }
                        User newUser = userService.createUser(userDTO);
                        if (!newUser.isActive()) {
                                return ResponseEntity.ok().body(ApiResponse.builder()
                                                .success(true)
                                                .message("Đăng ký thành công. Vui lòng kiểm tra email để kích hoạt tài khoản.")
                                                .payload(UserRegisterResponse.fromUser(newUser)) // Trả về info user
                                                                                                 // nhưng không có token
                                                .build());
                        }

                        String identifier = (userDTO.getEmail() != null && !userDTO.getEmail().isEmpty())
                                        ? userDTO.getEmail()
                                        : userDTO.getPhoneNumber();

                        String tokenGenerator = userService.login(identifier, userDTO.getPassword());
                        String userAgent = request.getHeader("User-Agent");
                        Token token = tokenService.addTokenEndRefreshToken(newUser, tokenGenerator,
                                        isMoblieDevice(userAgent));

                        return ResponseEntity.ok().body(ApiResponse.builder().success(true)
                                        .message(translate(MessageKeys.REGISTER_SUCCESS))
                                        .payload(
                                                        LoginResponse.builder()
                                                                        .token(token.getToken())
                                                                        .refreshToken(token.getRefreshToken())
                                                                        .user(UserRegisterResponse.fromUser(newUser))
                                                                        .build())
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(ApiResponse.builder()
                                        .error(e.getMessage())
                                        .message(translate(MessageKeys.ERROR_MESSAGE)).error(e.getMessage()).build());
                }
        }

        @PostMapping("/login")
        public ResponseEntity<ApiResponse<LoginResponse>> login(
                        @Valid @RequestBody UserLoginDTO userLoginDTO,
                        HttpServletRequest request,
                        BindingResult bindingResult) {
                try {
                        if (bindingResult.hasErrors()) {
                                List<String> errorMessages = bindingResult.getFieldErrors().stream()
                                                .map(DefaultMessageSourceResolvable::getDefaultMessage).toList();
                                return ResponseEntity.badRequest().body(
                                                ApiResponse.<LoginResponse>builder()
                                                                .message(translate(MessageKeys.LOGIN_FAILED))
                                                                .errors(errorMessages.stream()
                                                                                .map(this::translate)
                                                                                .toList())
                                                                .build());
                        }
                        String tokenGenerator = userService.login(
                                        userLoginDTO.getPhoneNumber(),
                                        userLoginDTO.getPassword());

                        // kiểm tra là điện thoại hay web đăng nhập
                        String userAgent = request.getHeader("User-Agent");
                        User user = userService.getUserDetailsFromToken(tokenGenerator);
                        Token token = tokenService.addTokenEndRefreshToken(user, tokenGenerator,
                                        isMoblieDevice(userAgent));

                        ApiResponse<LoginResponse> apiResponse = ApiResponse.<LoginResponse>builder()
                                        .success(true)
                                        .message(translate((MessageKeys.LOGIN_SUCCESS)))
                                        .payload(LoginResponse.builder()
                                                        .token(token.getToken())
                                                        .refreshToken(token.getRefreshToken())
                                                        .user(UserRegisterResponse.fromUser(user))
                                                        .build())
                                        .build();
                        return ResponseEntity.ok().body(apiResponse);
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(
                                        ApiResponse.<LoginResponse>builder()
                                                        .message(translate(MessageKeys.LOGIN_FAILED))
                                                        .error(e.getMessage()).build());
                }
        }

        // Lấy ra thông tin chi tiết của người dùng thông qua token truyền vào
        @GetMapping("/details")
        public ResponseEntity<ApiResponse<?>> getUserDetails(
                        @RequestHeader("Authorization") String authorizationHeader) {
                try {
                        if (!authorizationHeader.startsWith("Bearer ")) {
                                throw new RuntimeException("Invalid Authorization header");
                        }
                        String extractedToken = authorizationHeader.substring(7);
                        User user = userService.getUserDetailsFromToken(extractedToken);
                        return ResponseEntity.ok(ApiResponse.<UserResponse>builder().success(true)
                                        .payload(UserResponse.fromUser(user)).build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(
                                        ApiResponse.<UserResponse>builder()
                                                        .message(translate(MessageKeys.MESSAGE_ERROR_GET))
                                                        .error(e.getMessage()).build());
                }
        }

        @PostMapping("/refresh-token")
        public ResponseEntity<ApiResponse<LoginResponse>> refreshToken(@RequestBody RefreshTokenDTO refreshTokenDTO) {
                try {
                        ApiResponse<LoginResponse> apiResponse = ApiResponse.<LoginResponse>builder()
                                        .success(true)
                                        .message(translate(MessageKeys.REFRESH_TOKEN_SUCCESS))
                                        .payload(userService.refreshToken(refreshTokenDTO))
                                        .build();
                        return ResponseEntity.ok().body(apiResponse);
                } catch (Exception e) {
                        ApiResponse<LoginResponse> apiResponse = ApiResponse.<LoginResponse>builder()
                                        .message(translate(MessageKeys.ERROR_REFRESH_TOKEN))
                                        .error(e.getMessage()).build();
                        return ResponseEntity.badRequest().body(apiResponse);
                }
        }

        // kiểm tra xem thiết bị đang đăng nhập có phải mobile không
        private boolean isMoblieDevice(String userAgent) {
                return userAgent.toLowerCase().contains("mobile");
        }

        @PutMapping(value = "/details/{userId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        @Transactional
        @PreAuthorize("hasRole('ADMIN') OR hasRole('USER')")
        public ResponseEntity<ApiResponse<?>> updateUserDetails(
                        @PathVariable Long userId,
                        @ModelAttribute @Valid UpdateUserDTO updateUserDTO,
                        @RequestHeader("Authorization") String token) {
                try {
                        if (!token.startsWith("Bearer ")) {
                                throw new RuntimeException("Invalid Authorization header");
                        }
                        String extractedToken = token.substring(7);
                        User currentUser = userService.getUserDetailsFromToken(extractedToken);

                        // FIX: Cho phép ADMIN sửa bất kỳ user nào
                        boolean isAdmin = currentUser.getRole().getName().equalsIgnoreCase("ADMIN");
                        boolean isOwner = currentUser.getId().equals(userId);

                        if (!isAdmin && !isOwner) {
                                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                                                ApiResponse.builder()
                                                                .message(translate(MessageKeys.ACCESS_DENIED))
                                                                .error("Bạn không có quyền cập nhật thông tin người dùng này")
                                                                .build());
                        }

                        User updateUser = userService.updateUser(userId, updateUserDTO);
                        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                                        .success(true)
                                        .message(translate(MessageKeys.MESSAGE_UPDATE_GET))
                                        .payload(UserResponse.fromUser(updateUser)).build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(
                                        ApiResponse.<UserResponse>builder()
                                                        .message(translate(MessageKeys.MESSAGE_ERROR_GET))
                                                        .error(e.getMessage()).build());
                }
        }

        @PutMapping("/block/{userId}/{active}")
        @PreAuthorize("hasRole('ADMIN')")
        @Transactional
        public ResponseEntity<ApiResponse<?>> blockOrEnable(
                        @Valid @PathVariable("userId") long id,
                        @Valid @PathVariable("active") int active) {
                try {
                        userService.blockOrEnable(id, active > 0);
                        if (active > 0) {
                                return ResponseEntity.ok(ApiResponse.builder()
                                                .success(true)
                                                .message(translate(MessageKeys.USER_ID_UNLOCKED))
                                                .build());
                        }
                        return ResponseEntity.ok(ApiResponse.builder()
                                        .success(true)
                                        .message(translate(MessageKeys.USER_ID_LOCKED))
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.ok(ApiResponse.builder()
                                        .error(e.getMessage()).build());
                }
        }

        @GetMapping("")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<ApiResponse<?>> getAllUsers(
                        @RequestParam(defaultValue = "", name = "keyword", required = false) String keyword,
                        @RequestParam(defaultValue = "0", name = "page") int page,
                        @RequestParam(defaultValue = "10", name = "limit") int limit) {
                try {
                        PageRequest pageRequest = PageRequest.of(page, limit, Sort.by("id").ascending());
                        Page<UserResponse> usersPage = userService.findAllUsers(keyword, pageRequest)
                                        .map(UserResponse::fromUser);

                        return ResponseEntity.ok(ApiResponse.<Page<UserResponse>>builder()
                                        .success(true)
                                        .message(translate(MessageKeys.GET_INFORMATION_SUCCESS))
                                        .payload(usersPage)
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(ApiResponse.builder()
                                        .success(false)
                                        .message(translate(MessageKeys.MESSAGE_ERROR_GET))
                                        .error(e.getMessage())
                                        .build());
                }
        }

        @GetMapping("/all")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<ApiResponse<?>> getAllUsersNoPage() {
                try {
                        List<User> users = userService.findAllUsersNoPage(); // Lấy tất cả user
                        List<UserResponse> userResponses = users.stream()
                                        .map(UserResponse::fromUser)
                                        .toList();

                        return ResponseEntity.ok(ApiResponse.builder()
                                        .success(true)
                                        .message(translate(MessageKeys.GET_INFORMATION_SUCCESS))
                                        .payload(userResponses)
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(ApiResponse.builder()
                                        .success(false)
                                        .message(translate(MessageKeys.MESSAGE_ERROR_GET))
                                        .error(e.getMessage())
                                        .build());
                }
        }

        @GetMapping("/verify")
        public ResponseEntity<ApiResponse<?>> verifyEmail(@RequestParam("token") String token) {
                try {
                        userService.verifyEmail(token);
                        return ResponseEntity.ok(ApiResponse.builder()
                                        .success(true)
                                        .message("Xác thực email thành công")
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(ApiResponse.builder()
                                        .message("Xác thực thất bại")
                                        .error(e.getMessage())
                                        .build());
                }
        }

        @PostMapping("/resend-verification")
        public ResponseEntity<ApiResponse<?>> resendVerification(@RequestParam String email) {
                try {
                        userService.resendVerificationEmail(email);
                        return ResponseEntity.ok(ApiResponse.builder()
                                        .success(true)
                                        .message("Email xác thực đã được gửi lại")
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(ApiResponse.builder()
                                        .message("Gửi email thất bại")
                                        .error(e.getMessage())
                                        .build());
                }
        }

        @PostMapping("/verify-otp")
        public ResponseEntity<ApiResponse<?>> verifyOtp(@RequestBody VerifyUserDTO verifyDTO) {
                try {
                        userService.verifyUserByOtp(verifyDTO.getEmail(), verifyDTO.getOtp());
                        return ResponseEntity.ok(ApiResponse.builder()
                                        .success(true)
                                        .message("Xác thực tài khoản thành công")
                                        .build());
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(ApiResponse.builder()
                                        .message("Mã OTP không chính xác hoặc đã hết hạn")
                                        .build());
                }
        }

        @PutMapping("/reset-password/{userId}")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<?> resetPassword(
                        @PathVariable Long userId,
                        @RequestBody String newPassword) {
                try {
                        userService.resetPassword(userId, newPassword);
                        return ResponseEntity.ok("Mật khẩu đã được đặt lại thành công");
                } catch (Exception e) {
                        return ResponseEntity.badRequest().body(e.getMessage());
                }
        }
}
