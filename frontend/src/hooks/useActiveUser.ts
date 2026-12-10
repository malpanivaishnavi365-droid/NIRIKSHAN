import { useState, useEffect } from 'react';
import { UserProfile, AppRole } from '../types/auth';
import { getActiveUser } from '../api/client';

export const useActiveUser = (): UserProfile => {
  const [user, setUser] = useState<UserProfile>(getActiveUser());

  useEffect(() => {
    const handler = () => setUser(getActiveUser());
    window.addEventListener('nirikshan_user_changed', handler);
    return () => window.removeEventListener('nirikshan_user_changed', handler);
  }, []);

  return user;
};

export const useRole = (): AppRole => {
  return useActiveUser().role;
};

/**
 * Returns the set of navigation tabs available for a given role.
 * FIELD_INSPECTOR and GUEST have restricted navigation matching backend RBAC.
 */
export type AllowedTab =
  | 'dashboard'
  | 'projects'
  | 'map'
  | 'analytics'
  | 'jan_aavashyakta'
  | 'observations'
  | 'citizen_queue'
  | 'gov_login'
  | 'observability';

export const getTabsForRole = (role: AppRole): AllowedTab[] => {
  switch (role) {
    case 'NIRIKSHAN_ADMIN':
    case 'RISK_ANALYST':
      return ['dashboard', 'projects', 'map', 'analytics', 'citizen_queue', 'observability'];
    case 'DISTRICT_REVIEWER':
      return ['dashboard', 'projects', 'map', 'citizen_queue', 'observability'];
    case 'FIELD_INSPECTOR':
      return ['dashboard', 'map'];
    case 'GUEST':
      return ['dashboard', 'projects', 'map', 'jan_aavashyakta', 'observations', 'gov_login', 'observability'];
    default:
      return ['dashboard'];
  }
};
