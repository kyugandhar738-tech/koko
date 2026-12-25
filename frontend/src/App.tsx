import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';

const CustomerMenuPage = lazy(() =>
  import('./pages/CustomerMenuPage').then((m) => ({ default: m.CustomerMenuPage }))
);
const OwnerLayout = lazy(() =>
  import('./components/OwnerLayout').then((m) => ({ default: m.OwnerLayout }))
);
const OwnerAuthPage = lazy(() =>
  import('./pages/OwnerAuthPage').then((m) => ({ default: m.OwnerAuthPage }))
);
const OwnerForgotPasswordPage = lazy(() =>
  import('./pages/OwnerForgotPasswordPage').then((m) => ({ default: m.OwnerForgotPasswordPage }))
);
const OwnerResetPasswordPage = lazy(() =>
  import('./pages/OwnerResetPasswordPage').then((m) => ({ default: m.OwnerResetPasswordPage }))
);
const OwnerTodayPage = lazy(() =>
  import('./pages/OwnerTodayPage').then((m) => ({ default: m.OwnerTodayPage }))
);
const OwnerMenuPage = lazy(() =>
  import('./pages/OwnerMenuPage').then((m) => ({ default: m.OwnerMenuPage }))
);
const OwnerProfilePage = lazy(() =>
  import('./pages/OwnerProfilePage').then((m) => ({ default: m.OwnerProfilePage }))
);

function RequireAuth({ children }: { children: React.ReactNode }) {
  const { loading, ownerId } = useAuth();
  if (loading) {
    return <div className="py-16 text-center text-sm text-stone-500">Loading...</div>;
  }
  if (!ownerId) {
    return <Navigate to="/owner/login" replace />;
  }
  return <>{children}</>;
}

function PageFallback() {
  return <div className="py-16 text-center text-sm text-stone-500">Loading...</div>;
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Suspense fallback={<PageFallback />}>
          <Routes>
            <Route path="/m/:slug" element={<CustomerMenuPage />} />
            <Route path="/owner/login" element={<OwnerAuthPage mode="login" />} />
            <Route path="/owner/register" element={<OwnerAuthPage mode="register" />} />
            <Route path="/owner/forgot-password" element={<OwnerForgotPasswordPage />} />
            <Route path="/owner/reset-password" element={<OwnerResetPasswordPage />} />
            <Route
              path="/owner"
              element={
                <RequireAuth>
                  <OwnerLayout />
                </RequireAuth>
              }
            >
              <Route index element={<Navigate to="/owner/today" replace />} />
              <Route path="today" element={<OwnerTodayPage />} />
              <Route path="menu" element={<OwnerMenuPage />} />
              <Route path="profile" element={<OwnerProfilePage />} />
            </Route>
            <Route path="*" element={<Navigate to="/owner/today" replace />} />
          </Routes>
        </Suspense>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
