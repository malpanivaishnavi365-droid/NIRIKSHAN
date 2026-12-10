import React from 'react';
import { PriorityLevel } from '../types/assessment';
import { ShieldAlert, AlertTriangle, CheckCircle, Info } from 'lucide-react';

interface PriorityBadgeProps {
  level?: PriorityLevel | string | null;
  score?: number | null;
  showScore?: boolean;
}

export const PriorityBadge: React.FC<PriorityBadgeProps> = ({ level = 'NOT_EVALUATED', score, showScore = true }) => {
  const normLevel = (level || 'NOT_EVALUATED').toUpperCase() as PriorityLevel;

  const config: Record<
    PriorityLevel,
    { bg: string; text: string; border: string; icon: React.ReactNode; label: string }
  > = {
    CRITICAL: {
      bg: 'bg-[#F7EEEB]',
      text: 'text-[#8C4D3B]',
      border: 'border-[#E5CBC3]',
      icon: <ShieldAlert className="h-3.5 w-3.5 text-[#A65D48]" />,
      label: 'Critical Priority',
    },
    HIGH: {
      bg: 'bg-[#FAF4E8]',
      text: 'text-[#9E6E2D]',
      border: 'border-[#EAD7BC]',
      icon: <ShieldAlert className="h-3.5 w-3.5 text-[#C18B45]" />,
      label: 'High Priority',
    },
    MODERATE: {
      bg: 'bg-[#EFF4F8]',
      text: 'text-[#3B596F]',
      border: 'border-[#C6D8E3]',
      icon: <AlertTriangle className="h-3.5 w-3.5 text-[#4A6B82]" />,
      label: 'Moderate Priority',
    },
    LOW: {
      bg: 'bg-[#E8EFEA]',
      text: 'text-[#264839]',
      border: 'border-[#BCD2C4]',
      icon: <CheckCircle className="h-3.5 w-3.5 text-[#315B48]" />,
      label: 'Low Priority',
    },
    NOT_EVALUATED: {
      bg: 'bg-[#F0ECE1]',
      text: 'text-[#5A625C]',
      border: 'border-[#D8D5CB]',
      icon: <Info className="h-3.5 w-3.5 text-[#6E7570]" />,
      label: 'Not Evaluated',
    },
  };

  const current = config[normLevel] || config.NOT_EVALUATED;

  return (
    <span
      className={`inline-flex items-center space-x-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border ${current.bg} ${current.text} ${current.border}`}
    >
      {current.icon}
      <span>{current.label}</span>
      {showScore && score !== null && score !== undefined && (
        <span className="ml-1 px-1.5 py-0.2 rounded bg-black/5 font-mono text-[11px] text-[#343A35] border border-black/10">
          {score.toFixed(1)}
        </span>
      )}
    </span>
  );
};
