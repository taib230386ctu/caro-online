
package com.caro.controller;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @GetMapping("/me")
    public Map<String, Object> getCurrentUser(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {

        // Kiem tra header Authorization
        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Thieu Firebase ID Token"
            );
        }

        String idToken =
                authorization.substring(7).trim();

        if (idToken.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Token trong"
            );
        }

        try {
            // Xac minh Firebase ID Token
            FirebaseToken decodedToken =
                    FirebaseAuth.getInstance()
                            .verifyIdToken(idToken);

            String uid = decodedToken.getUid();
            String email = decodedToken.getEmail();

            return Map.of(
                    "authenticated", true,
                    "uid", uid,
                    "email", email == null ? "" : email
            );

        } catch (FirebaseAuthException e) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Token khong hop le hoac het han"
            );
        }
    }
}
