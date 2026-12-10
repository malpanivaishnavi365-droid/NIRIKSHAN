import React from 'react';
import { CompletenessStatus } from '../types/assessment';
import { Database } from 'lucide-react';

interface CompletenessGaugeProps {
  value: number | null; // 0.0 to 1.0
  status?: CompletenessStatus | string | null;
}

export const CompletenessGauge: React.FC<CompletenessGaugeProps> = ({ value, status }) => {
  const percentage = Math.round((value ?? 0) * 100);
  const isComplete = percentage >= 80;

  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between text-xs">
        <span className="text-[#5B635D] flex items-center space-x-1.5 font-medium">
          <Database className="h-3.5 w-3.5 text-[#315B48]" />
          <span>Data Completeness ({percentage}%)</span>
        </span>
        {status && (
          <span
            className={`text-[10px] font-semibold px-2 py-0.5 rounded border ${
              isComplete
                ? 'bg-[#E8EFEA] text-[#264839] border-[#BCD2C4]'
                : 'bg-[#FAF4E8] text-[#9E6E2D] border-[#EAD7BC]'
            }`}
          >
            {isComplete ? 'Complete Evidence' : 'Field Verification Recommended'}
          </span>
        )}
      </div>

      <div className="w-full bg-[#E5E1D7] rounded-full h-2 overflow-hidden border border-[#D4CEBF]">
        <div
          className={`h-full transition-all duration-500 rounded-full ${
            percentage >= 80
              ? 'bg-[#315B48]'
              : percentage >= 50
              ? 'bg-[#C18B45]'
              : 'bg-[#A65D48]'
          }`}
          style={{ width: `${Math.min(100, Math.max(0, percentage))}%` }}
        />
      </div>
    </div>
  );
};
