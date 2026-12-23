import { Component, DestroyRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../core/services/auth';
import { RegistrationRequest } from '../../models/registration-request';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './register.html',
  styleUrl: './register.css'
})
export class RegisterComponent {
  username = '';
  email = '';
  password = '';
  confirmPassword = '';

  loading = false;
  errorMessage = '';
  successMessage = '';

  constructor(
    private authService: AuthService,
    private router: Router,
    private destroyRef: DestroyRef
  ) {}

  get passwordsMatch(): boolean {
    return this.password === this.confirmPassword;
  }

  register(): void {
    this.errorMessage = '';
    this.successMessage = '';

    if (!this.passwordsMatch) {
      this.errorMessage = 'Passwords do not match.';
      return;
    }

    if (new TextEncoder().encode(this.password).length > 72) {
      this.errorMessage = 'Password must not exceed 72 UTF-8 bytes.';
      return;
    }

    const request: RegistrationRequest = {
      username: this.username.trim(),
      email: this.email.trim(),
      password: this.password
    };

    this.loading = true;

    this.authService.register(request)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.loading = false;
          this.successMessage =
            `Account created for ${response.username}. Please check your email and verify your account before logging in.`;

          this.username = '';
          this.email = '';
          this.password = '';
          this.confirmPassword = '';
        },
        error: (error) => {
          this.loading = false;
          this.errorMessage =
            error?.error?.message ||
            error?.message ||
            'Registration failed. Please try again.';
        }
      });
  }
}