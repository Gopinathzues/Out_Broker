
import axiosClient from "./axiosClient";

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export type UserRole =
  | "TENANT"
  | "LANDLORD"
  | "BROKER"
  | "ADMIN";

export type VerificationStatus =
  | "UNVERIFIED"
  | "BASIC_VERIFIED"
  | "DOCUMENT_VERIFIED"
  | "FULLY_VERIFIED"
  | "REJECTED";

export interface SendOtpRequest {
  phoneNumber: string;
}

export interface VerifyOtpRequest {
  phoneNumber: string;
  otp: string;
  deviceInfo?: string;
  fullName?: string;
  role?: "TENANT" | "LANDLORD";
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  userId: string;
  phoneNumber: string;
  role: UserRole;
  verificationStatus: VerificationStatus;
}

export interface UserProfileResponse {
  id: string;
  phoneNumber: string;
  fullName: string | null;
  email: string | null;
  role: UserRole;
  verificationStatus: VerificationStatus;
  createdAt: string;
  updatedAt: string;
}

export const authApi = {
  sendOtp: (phoneNumber: string) =>
    axiosClient.post<ApiResponse<unknown>>(
      "/auth/send-otp",
      { phoneNumber } satisfies SendOtpRequest
    ),

  verifyOtp: (request: VerifyOtpRequest) =>
    axiosClient.post<ApiResponse<AuthResponse>>(
      "/auth/verify-otp",
      request
    ),

  getCurrentUser: () =>
    axiosClient.get<ApiResponse<UserProfileResponse>>(
      "/users/me"
    ),
};
