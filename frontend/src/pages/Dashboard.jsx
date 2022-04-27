import React, { useState, useEffect } from 'react';
import { Shield, ShieldAlert, Activity, Users, Skull, Play } from 'lucide-react';
import wsService from '../services/websocket';
import { adminApi, simulationApi } from '../services/api';
import LiveAlerts from '../components/LiveAlerts';
import RiskChart from '../components/RiskChart';
import SuspectsTable from '../components/SuspectsTable';

export default function Dashboard() {
  const [stats, setStats] = useState({
    activePlayers: 0,
    cleanPlayers: 0,
    suspiciousPlayers: 0,
    cheaterPlayers: 0,
    bannedPlayers: 0,
    topSuspects: []
  });
  const [alerts, setAlerts] = useState([]);
  const [simulating, setSimulating] = useState(false);

  useEffect(() => {
    // Initial fetch
    adminApi.getStats().then(setStats).catch(console.error);

    // Connect WebSocket
    wsService.connect(() => {
      // Subscribe to stats
      wsService.subscribe('/topic/stats', (data) => {
        setStats(data);
      });

      // Subscribe to alerts
      wsService.subscribe('/topic/alerts', (alert) => {
        setAlerts(prev => [alert, ...prev].slice(0, 50)); // Keep last 50
      });
    });

    return () => {
      wsService.disconnect();
    };
  }, []);

  const handleSimulate = async () => {
    try {
      setSimulating(true);
      await simulationApi.triggerSimulation(25, true);
    } catch (error) {
      console.error("Simulation failed:", error);
    } finally {
      setTimeout(() => setSimulating(false), 1000);
    }
  };

  const handleBan = async (playerId) => {
    await adminApi.banPlayer(playerId);
  };

  const handleUnban = async (playerId) => {
    await adminApi.unbanPlayer(playerId);
  };

  return (
    <div className="animate-slide-in">
      <div className="dashboard-header">
        <div>
          <h1 className="header-title">VANGUARD SECURE</h1>
          <p className="header-subtitle">Real-time Anti-Cheat Operations Center</p>
        </div>
        
        <button 
          onClick={handleSimulate}
          disabled={simulating}
          className="btn btn-primary"
        >
          <Play size={16} fill="currentColor" />
          {simulating ? "Injecting Events..." : "Run Live Simulation"}
        </button>
      </div>

      {/* KPI Cards */}
      <div className="dashboard-grid" style={{ marginBottom: '1.5rem' }}>
        <div className="col-span-3 glass-panel">
          <div className="flex justify-between items-center mb-4">
            <h3 className="text-gray font-semibold">Active Players</h3>
            <Users size={20} className="text-gray" />
          </div>
          <p className="text-3xl font-bold">{stats.activePlayers.toLocaleString()}</p>
        </div>

        <div className="col-span-3 glass-panel">
          <div className="flex justify-between items-center mb-4">
            <h3 className="text-gray font-semibold">Clean Status</h3>
            <Shield size={20} style={{ color: 'var(--status-clean)' }} />
          </div>
          <p className="text-3xl font-bold" style={{ color: 'var(--status-clean)' }}>
            {stats.cleanPlayers.toLocaleString()}
          </p>
        </div>

        <div className="col-span-3 glass-panel" style={{ borderColor: stats.suspiciousPlayers > 0 ? 'rgba(245,158,11,0.3)' : '' }}>
          <div className="flex justify-between items-center mb-4">
            <h3 className="text-gray font-semibold">Suspicious Activity</h3>
            <Activity size={20} style={{ color: 'var(--status-suspicious)' }} />
          </div>
          <p className="text-3xl font-bold" style={{ color: 'var(--status-suspicious)' }}>
            {stats.suspiciousPlayers.toLocaleString()}
          </p>
        </div>

        <div className="col-span-3 glass-panel" style={{ borderColor: stats.cheaterPlayers > 0 ? 'rgba(239,68,68,0.5)' : '' }}>
          <div className="flex justify-between items-center mb-4">
            <h3 className="text-gray font-semibold">Critical Detections</h3>
            <Skull size={20} style={{ color: 'var(--status-danger)' }} />
          </div>
          <div className="flex items-end gap-2">
            <p className="text-3xl font-bold" style={{ color: 'var(--status-danger)' }}>
              {stats.cheaterPlayers.toLocaleString()}
            </p>
            <p className="text-sm text-gray mb-1">({stats.bannedPlayers} banned)</p>
          </div>
        </div>
      </div>

      <div className="dashboard-grid">
        {/* Left Column: Alerts & Chart */}
        <div className="col-span-4" style={{ display: 'flex', flexDirection: 'column', gap: '1.5rem' }}>
          <div className="glass-panel" style={{ flex: 1 }}>
            <div className="flex items-center gap-2 mb-4">
              <ShieldAlert size={20} style={{ color: 'var(--status-danger)' }} />
              <h2 className="font-semibold">Live Threat Feed</h2>
            </div>
            <LiveAlerts alerts={alerts} />
          </div>
          
          <div className="glass-panel" style={{ height: '300px' }}>
            <h2 className="font-semibold mb-4 text-gray">System Threat Level</h2>
            <RiskChart 
              clean={stats.cleanPlayers} 
              suspicious={stats.suspiciousPlayers} 
              cheater={stats.cheaterPlayers} 
            />
          </div>
        </div>

        {/* Right Column: Suspects Table */}
        <div className="col-span-8 glass-panel">
          <h2 className="font-semibold mb-4 text-gray">Priority Target List</h2>
          <SuspectsTable 
            suspects={stats.topSuspects} 
            onBan={handleBan}
            onUnban={handleUnban}
          />
        </div>
      </div>
    </div>
  );
}
