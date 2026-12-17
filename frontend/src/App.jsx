import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ThemeProvider } from './context/ThemeContext';
import { ChatProvider } from './context/ChatContext';
import { Navbar } from './components/Navbar';
import { ProtectedRoute } from './components/ProtectedRoute';
import { ToastContainer } from './components/ToastContainer';

import { LandingPage } from './pages/LandingPage';
import { HomePage } from './pages/HomePage';
import { ExploreMapPage } from './pages/ExploreMapPage';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { ForgotPasswordPage } from './pages/ForgotPasswordPage';
import { ReportIssuePage } from './pages/ReportIssuePage';
import { IssueDetailPage } from './pages/IssueDetailPage';
import { StaffDashboard } from './pages/StaffDashboard';
import { AdminDashboard } from './pages/AdminDashboard';
import { MyReportsPage } from './pages/MyReportsPage';
import { AiCivicAssistant } from './components/AiCivicAssistant';
import { StaffOperationsCopilot } from './components/StaffOperationsCopilot';
import { AdminExecutiveCopilot } from './components/AdminExecutiveCopilot';

const RootGate = () => {
  const { isAuthenticated, loading } = useAuth();
  if (loading) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center">
        <div className="w-5 h-5 border-2 border-zinc-300 dark:border-zinc-700 border-t-zinc-900 dark:border-t-zinc-100 rounded-full animate-spin" />
      </div>
    );
  }
  return isAuthenticated ? <HomePage /> : <LandingPage />;
};

export function App() {
  return (
    <BrowserRouter>
      <ThemeProvider>
        <AuthProvider>
          <ChatProvider>
            <div className="h-screen max-h-screen w-screen flex flex-col bg-zinc-50 dark:bg-[#08090a] text-zinc-900 dark:text-zinc-100 transition-colors duration-150 overflow-hidden">
              <Navbar />
              <ToastContainer />
              {/* Content Area: Main Dashboard (scrollable) and AI Civic Assistant (fixed top-to-bottom) */}
              <div className="flex-1 min-h-0 flex flex-row overflow-hidden w-full">
                <div className="flex-1 min-w-0 flex flex-col overflow-y-auto h-full">
                  <main className="flex-1">
                    <Routes>
                      {/* Public Landing & Auth Routes */}
                      <Route path="/" element={<RootGate />} />
                      <Route path="/login" element={<LoginPage />} />
                      <Route path="/register" element={<RegisterPage />} />
                      <Route path="/forgot-password" element={<ForgotPasswordPage />} />

                      {/* Authenticated Routes */}
                      <Route
                        path="/dashboard"
                        element={
                          <ProtectedRoute>
                            <HomePage />
                          </ProtectedRoute>
                        }
                      />
                      <Route
                        path="/map"
                        element={
                          <ProtectedRoute>
                            <ExploreMapPage />
                          </ProtectedRoute>
                        }
                      />
                      <Route
                        path="/issues/:id"
                        element={
                          <ProtectedRoute>
                            <IssueDetailPage />
                          </ProtectedRoute>
                        }
                      />

                      {/* Protected Resident Routes */}
                      <Route
                        path="/report-issue"
                        element={
                          <ProtectedRoute allowedRoles={['ROLE_RESIDENT']}>
                            <ReportIssuePage />
                          </ProtectedRoute>
                        }
                      />
                      <Route
                        path="/my-reports"
                        element={
                          <ProtectedRoute allowedRoles={['ROLE_RESIDENT']}>
                            <MyReportsPage />
                          </ProtectedRoute>
                        }
                      />

                      {/* Protected Staff Routes */}
                      <Route
                        path="/staff"
                        element={
                          <ProtectedRoute allowedRoles={['ROLE_STAFF', 'ROLE_ADMIN']}>
                            <StaffDashboard />
                          </ProtectedRoute>
                        }
                      />

                      {/* Protected Admin Routes */}
                      <Route
                        path="/admin"
                        element={
                          <ProtectedRoute allowedRoles={['ROLE_ADMIN']}>
                            <AdminDashboard />
                          </ProtectedRoute>
                        }
                      />

                      {/* Fallback */}
                      <Route path="*" element={<Navigate to="/" replace />} />
                    </Routes>
                  </main>
                  <footer className="bg-white/80 dark:bg-[#0c0d10] border-t border-zinc-200/80 dark:border-white/[0.08] py-5 text-center text-xs text-zinc-500 dark:text-zinc-400 backdrop-blur-md transition-colors duration-150 shrink-0">
                    &copy; 2026 CityReporter Platform &bull; Public Infrastructure & Civic Resolution
                  </footer>
                </div>

                {/* AI Copilots: Side-by-side push layout (pushes dashboard left when open) */}
                <StaffOperationsCopilot />
                <AdminExecutiveCopilot />
                <AiCivicAssistant />
              </div>
            </div>
          </ChatProvider>
        </AuthProvider>
      </ThemeProvider>
    </BrowserRouter>
  );
}

export default App;
