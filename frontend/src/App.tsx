import { Navigate, Route, Routes } from 'react-router'

import LoginPage from './pages/LoginPage'
import DashboardPage from './pages/DashboardPage'
import EnquiriesPage from './pages/EnquiriesPage'
import AdmissionsPage from './pages/AdmissionsPage'

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/login" replace />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/dashboard" element={<DashboardPage />} />
      <Route path="/enquiries" element={<EnquiriesPage />} />
      <Route path="/admissions" element={<AdmissionsPage />} />
      <Route path="*" element={<Navigate to="/login" replace />} />
    </Routes>
  )
}