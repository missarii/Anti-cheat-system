import React from 'react';
import { PieChart, Pie, Cell, ResponsiveContainer, Tooltip } from 'recharts';

export default function RiskChart({ clean, suspicious, cheater }) {
  const data = [
    { name: 'Clean', value: clean, color: '#10B981' },
    { name: 'Suspicious', value: suspicious, color: '#F59E0B' },
    { name: 'Cheater', value: cheater, color: '#EF4444' },
  ];

  const total = clean + suspicious + cheater;
  
  if (total === 0) {
    return <div className="h-full flex items-center justify-center text-gray">No data available</div>;
  }

  return (
    <ResponsiveContainer width="100%" height="100%">
      <PieChart>
        <Pie
          data={data}
          cx="50%"
          cy="50%"
          innerRadius={60}
          outerRadius={80}
          paddingAngle={5}
          dataKey="value"
          stroke="none"
        >
          {data.map((entry, index) => (
            <Cell key={`cell-${index}`} fill={entry.color} />
          ))}
        </Pie>
        <Tooltip 
          contentStyle={{ 
            backgroundColor: '#121214', 
            borderColor: '#27272A',
            borderRadius: '8px',
            color: '#F3F4F6'
          }}
          itemStyle={{ color: '#F3F4F6' }}
        />
      </PieChart>
    </ResponsiveContainer>
  );
}
