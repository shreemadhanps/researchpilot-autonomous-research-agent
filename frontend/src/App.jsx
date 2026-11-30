import { Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import Dashboard from './pages/Dashboard';
import ResearchDiscovery from './pages/ResearchDiscovery';
import PaperAnalysis from './pages/PaperAnalysis';
import ResearchLibrary from './pages/ResearchLibrary';
import SmartNotes from './pages/SmartNotes';
import StudyPlanner from './pages/StudyPlanner';
import AgentMonitoring from './pages/AgentMonitoring';
import Reports from './pages/Reports';
import Settings from './pages/Settings';

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Dashboard />} />
        <Route path="/discovery" element={<ResearchDiscovery />} />
        <Route path="/analysis" element={<PaperAnalysis />} />
        <Route path="/library" element={<ResearchLibrary />} />
        <Route path="/notes" element={<SmartNotes />} />
        <Route path="/planner" element={<StudyPlanner />} />
        <Route path="/agent" element={<AgentMonitoring />} />
        <Route path="/reports" element={<Reports />} />
        <Route path="/settings" element={<Settings />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
