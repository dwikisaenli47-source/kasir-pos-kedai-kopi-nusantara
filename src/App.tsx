import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { AuthProvider } from './lib/supabase';
import { useSmoothScroll } from './lib/motion';
import { RouteGuard } from './components/RouteGuard';
import { PortalPage } from './pages/PortalPage';
import { KasirPage } from './pages/KasirPage';
import { DapurPage } from './pages/DapurPage';
import { AntrianPage } from './pages/AntrianPage';
import { RekapPage } from './pages/RekapPage';

function AppShell() {
  const location = useLocation();
  const smoothScrollEnabled = location.pathname !== '/antrian';
  useSmoothScroll(smoothScrollEnabled, location.pathname);

  return (
    <Routes>
      <Route path="/" element={<PortalPage />} />
      <Route
        path="/kasir"
        element={
          <RouteGuard route="/kasir">
            <KasirPage />
          </RouteGuard>
        }
      />
      <Route
        path="/dapur"
        element={
          <RouteGuard route="/dapur">
            <DapurPage />
          </RouteGuard>
        }
      />
      <Route
        path="/antrian"
        element={
          <RouteGuard route="/antrian">
            <AntrianPage />
          </RouteGuard>
        }
      />
      <Route
        path="/rekap"
        element={
          <RouteGuard route="/rekap">
            <RekapPage />
          </RouteGuard>
        }
      />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppShell />
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
