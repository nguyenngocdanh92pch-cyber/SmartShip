import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import AdminLayout from './components/AdminLayout';
import Login from './pages/Login';
import Dashboard from './pages/Dashboard';
import CustomerManagement from './pages/CustomerManagement';
import DriverManagement from './pages/DriverManagement';
import ShipmentManagement from './pages/ShipmentManagement';
import PromotionManagement from './pages/PromotionManagement';
import LiveMonitoring from './pages/LiveMonitoring';
import AdvancedAnalytics from './pages/AdvancedAnalytics';
import ChatbotKnowledge from './pages/ChatbotKnowledge';
import SystemSettings from './pages/SystemSettings';

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route
        path="/"
        element={
          <ProtectedRoute>
            <AdminLayout />
          </ProtectedRoute>
        }
      >
        <Route index element={<Dashboard />} />
        <Route path="customers" element={<CustomerManagement />} />
        <Route path="drivers" element={<DriverManagement />} />
        <Route path="shipments" element={<ShipmentManagement />} />
        <Route path="promotions" element={<PromotionManagement />} />
        <Route path="live" element={<LiveMonitoring />} />
        <Route path="analytics" element={<AdvancedAnalytics />} />
        <Route path="settings" element={<SystemSettings />} />
        <Route path="chatbot-knowledge" element={<ChatbotKnowledge />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
