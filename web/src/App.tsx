import { Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { Toaster } from './components/ui/sonner';
import { Layout } from './components/Layout';
import { HomePage } from './pages/HomePage';
import { HubPage } from './pages/HubPage';
import { HubDetailPage } from './pages/HubDetailPage';
import { SharePage } from './pages/SharePage';
import { MePage } from './pages/MePage';
import { NotFoundPage } from './pages/NotFoundPage';

export function App() {
  return (
    <AuthProvider>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<HomePage />} />
          <Route path="/hub" element={<HubPage />} />
          <Route path="/hub/:id" element={<HubDetailPage />} />
          <Route path="/s/:code" element={<SharePage />} />
          <Route path="/me" element={<MePage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
      <Toaster />
    </AuthProvider>
  );
}
