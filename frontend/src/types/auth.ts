// User Authentication & Government Role Profiles for NIRIKSHAN

export type AppRole = 'NIRIKSHAN_ADMIN' | 'RISK_ANALYST' | 'DISTRICT_REVIEWER' | 'FIELD_INSPECTOR' | 'GUEST';

export interface UserProfile {
  id: string;
  name: string;
  role: AppRole;
  state?: string;
  district?: string;
  nationwideAccess: boolean;
  token: string;
  badge: string;
}

// Preconfigured government test identities matching the security verification scenarios
export const PRESET_USERS: Record<string, UserProfile> = {
  admin_nationwide: {
    id: 'usr-admin-01',
    name: 'Ministry Admin (Nationwide)',
    role: 'NIRIKSHAN_ADMIN',
    nationwideAccess: true,
    token: 'mock-jwt-admin-nationwide',
    badge: 'Nationwide Authority',
  },
  analyst_up: {
    id: 'usr-analyst-up',
    name: 'State Risk Analyst (Uttar Pradesh)',
    role: 'RISK_ANALYST',
    state: 'Uttar Pradesh',
    nationwideAccess: false,
    token: 'mock-jwt-analyst-up',
    badge: 'State: Uttar Pradesh',
  },
  reviewer_varanasi: {
    id: 'usr-reviewer-varanasi',
    name: 'District Reviewer (Varanasi)',
    role: 'DISTRICT_REVIEWER',
    state: 'Uttar Pradesh',
    district: 'Varanasi',
    nationwideAccess: false,
    token: 'mock-jwt-reviewer-varanasi',
    badge: 'District: Varanasi, UP',
  },
  reviewer_gorakhpur: {
    id: 'usr-reviewer-gorakhpur',
    name: 'District Reviewer (Gorakhpur)',
    role: 'DISTRICT_REVIEWER',
    state: 'Uttar Pradesh',
    district: 'Gorakhpur',
    nationwideAccess: false,
    token: 'mock-jwt-reviewer-gorakhpur',
    badge: 'District: Gorakhpur, UP',
  },
  inspector_varanasi: {
    id: 'usr-inspector-varanasi',
    name: 'Field Inspector (Varanasi)',
    role: 'FIELD_INSPECTOR',
    state: 'Uttar Pradesh',
    district: 'Varanasi',
    nationwideAccess: false,
    token: 'mock-jwt-inspector-varanasi',
    badge: 'Field: Varanasi, UP',
  },
  inspector_gorakhpur: {
    id: 'usr-inspector-gorakhpur',
    name: 'Field Inspector (Gorakhpur)',
    role: 'FIELD_INSPECTOR',
    state: 'Uttar Pradesh',
    district: 'Gorakhpur',
    nationwideAccess: false,
    token: 'mock-jwt-inspector-gorakhpur',
    badge: 'Field: Gorakhpur, UP',
  },
  guest_public: {
    id: 'usr-guest-public',
    name: 'Public Citizen (Guest)',
    role: 'GUEST',
    nationwideAccess: false,
    token: '',
    badge: 'Public Portal (Read-Only)',
  },
};
