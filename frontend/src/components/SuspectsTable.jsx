import React from 'react';
import { ShieldBan, ShieldCheck } from 'lucide-react';

export default function SuspectsTable({ suspects, onBan, onUnban }) {
  if (!suspects || suspects.length === 0) {
    return <div className="text-gray p-4 text-center">No suspects currently tracked.</div>;
  }

  const getStatusBadge = (status, banned) => {
    if (banned) return <span className="status-badge status-banned">BANNED</span>;
    switch (status) {
      case 'FLAGGED': return <span className="status-badge status-danger">FLAGGED</span>;
      case 'SUSPICIOUS': return <span className="status-badge status-suspicious">SUSPICIOUS</span>;
      default: return <span className="status-badge status-clean">CLEAN</span>;
    }
  };

  return (
    <div style={{ overflowX: 'auto' }}>
      <table className="data-table">
        <thead>
          <tr>
            <th>Player ID</th>
            <th>Status</th>
            <th>Risk Score</th>
            <th>Violations</th>
            <th>Active Window</th>
            <th>Avg Cursor Speed</th>
            <th>Max Speed</th>
            <th>Avg APS</th>
            <th>Action</th>
          </tr>
        </thead>
        <tbody>
          {suspects.map((player) => (
            <tr key={player.playerId}>
              <td className="font-mono text-sm">{player.playerId}</td>
              <td>{getStatusBadge(player.status, player.shadowBanned)}</td>
              <td>
                <span className={`font-mono font-bold ${player.riskScore >= 70 ? 'text-red-500' : 'text-yellow-500'}`}>
                  {player.riskScore.toFixed(1)}
                </span>
              </td>
              <td>
                {player.flags > 0 ? (
                  <div>
                    <span className="text-xs text-gray">{player.flags} flags</span>
                    <br />
                    <span className="text-xs">{player.lastFlagReason}</span>
                  </div>
                ) : (
                  <span className="text-gray">-</span>
                )}
              </td>
              <td className="font-mono text-xs text-gray">{player.lastActiveWindow || 'N/A'}</td>
              <td className="font-mono text-xs text-gray">{player.avgCursorSpeed?.toFixed(1) || '0.0'} px/ms</td>
              <td className="font-mono text-xs text-gray">{player.maxSpeed?.toFixed(1) || '0.0'} u/s</td>
              <td className="font-mono text-xs text-gray">{player.avgAps?.toFixed(1) || '0.0'}</td>
              <td>
                {player.shadowBanned ? (
                  <button 
                    onClick={() => onUnban(player.playerId)}
                    className="btn btn-ghost text-xs"
                  >
                    <ShieldCheck size={14} className="mr-1" /> Unban
                  </button>
                ) : (
                  <button 
                    onClick={() => onBan(player.playerId)}
                    className="btn btn-danger text-xs"
                  >
                    <ShieldBan size={14} className="mr-1" /> Ban
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
