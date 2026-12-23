
import type { ReactNode } from "react";
import {
  Navigate,
  useLocation,
} from "react-router-dom";

import {
  useAuth,
  type UserRole,
} from "../context/AuthContext";

interface ProtectedRouteProps {
  children: ReactNode;
  allowedRoles?: UserRole[];
  requireFullyVerified?: boolean;
}

function ProtectedRoute({
  children,
  allowedRoles,
  requireFullyVerified = false,
}: ProtectedRouteProps) {
  const {
    user,
    isAuthenticated,
  } = useAuth();

  const location = useLocation();

  /*
   * ---------------------------------------------------------
   * 1. NOT AUTHENTICATED
   * ---------------------------------------------------------
   */
  if (!isAuthenticated) {
    return (
      <Navigate
        to="/register"
        replace
        state={{
          from:
            location.pathname +
            location.search,
        }}
      />
    );
  }

  /*
   * ---------------------------------------------------------
   * 2. ROLE CHECK
   * ---------------------------------------------------------
   */
  if (
    allowedRoles &&
    (
      !user?.role ||
      !allowedRoles.includes(user.role)
    )
  ) {
    return (
      <Navigate
        to="/home"
        replace
      />
    );
  }

  /*
   * ---------------------------------------------------------
   * 3. VERIFICATION CHECK
   * ---------------------------------------------------------
   */
  if (requireFullyVerified) {
    const status =
      user?.verificationStatus?.toUpperCase();

    if (status !== "FULLY_VERIFIED") {
      return (
        <Navigate
          to="/verification"
          replace
          state={{
            from:
              location.pathname +
              location.search,
          }}
        />
      );
    }
  }

  return <>{children}</>;
}

export default ProtectedRoute;
