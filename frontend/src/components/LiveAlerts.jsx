import React from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { format } from 'date-fns';

export default function LiveAlerts({ alerts }) {
  if (!alerts || alerts.length === 0) {
    return (
      <div className="flex items-center justify-center h-[400px] text-gray text-sm mono">
        Listening for anomalies...
      </div>
    );
  }

  return (
    <div style={{ height: '400px', overflowY: 'auto', paddingRight: '0.5rem' }}>
      <AnimatePresence>
        {alerts.map((alert) => (
          <motion.div
            key={alert.alertId}
            initial={{ opacity: 0, x: -20, height: 0 }}
            animate={{ opacity: 1, x: 0, height: 'auto' }}
            exit={{ opacity: 0, x: 20, height: 0 }}
            className="mb-3"
          >
            <div 
              style={{
                background: alert.severity === 'CRITICAL' 
                  ? 'rgba(239, 68, 68, 0.1)' 
                  : 'rgba(245, 158, 11, 0.1)',
                borderLeft: `4px solid ${alert.severity === 'CRITICAL' ? 'var(--status-danger)' : 'var(--status-suspicious)'}`,
                padding: '0.75rem',
                borderRadius: '0 8px 8px 0',
              }}
            >
              <div className="flex justify-between items-start mb-1">
                <span className="text-sm font-semibold text-white">
                  {alert.message}
                </span>
                <span className="text-xs text-gray mono">
                  {format(new Date(alert.timestamp), 'HH:mm:ss')}
                </span>
              </div>
              <p className="text-xs text-gray mono mt-1">
                {alert.details}
              </p>
            </div>
          </motion.div>
        ))}
      </AnimatePresence>
    </div>
  );
}
