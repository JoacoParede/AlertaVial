package com.example.alertavial;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnLogin, btnRegistro;
    private ProgressBar pbLogin;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mAuth = FirebaseAuth.getInstance();

        if (mAuth.getCurrentUser() != null) {
            irAMain();
            return;
        }

        setContentView(R.layout.activity_login);

        etEmail = findViewById(R.id.etEmailLogin);
        etPassword = findViewById(R.id.etPasswordLogin);
        btnLogin = findViewById(R.id.btnIniciarSesion);
        btnRegistro = findViewById(R.id.btnRegistrarUsuario);
        pbLogin = findViewById(R.id.pbLogin);

        btnLogin.setOnClickListener(v -> autenticarUsuario(false));
        btnRegistro.setOnClickListener(v -> autenticarUsuario(true));
    }

    private void autenticarUsuario(boolean esRegistro) {
        String email = etEmail.getText().toString().trim();
        String pass = etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Ingrese un correo válido");
            return;
        }
        if (TextUtils.isEmpty(pass) || pass.length() < 6) {
            etPassword.setError("Mínimo 6 caracteres");
            return;
        }

        pbLogin.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);
        btnRegistro.setEnabled(false);

        if (esRegistro) {
            mAuth.createUserWithEmailAndPassword(email, pass)
                    .addOnCompleteListener(task -> {
                        pbLogin.setVisibility(View.GONE);
                        btnLogin.setEnabled(true);
                        btnRegistro.setEnabled(true);
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Cuenta creada con éxito", Toast.LENGTH_SHORT).show();
                            irAMain();
                        } else {
                            Toast.makeText(this, "Error al registrar: " +
                                    (task.getException() != null ? task.getException().getMessage() : ""), Toast.LENGTH_LONG).show();
                        }
                    });
        } else {
            mAuth.signInWithEmailAndPassword(email, pass)
                    .addOnCompleteListener(task -> {
                        pbLogin.setVisibility(View.GONE);
                        btnLogin.setEnabled(true);
                        btnRegistro.setEnabled(true);
                        if (task.isSuccessful()) {
                            irAMain();
                        } else {
                            Toast.makeText(this, "Credenciales incorrectas o usuario inexistente", Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }

    private void irAMain() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}