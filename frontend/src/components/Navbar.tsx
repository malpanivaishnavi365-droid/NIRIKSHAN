import React from 'react';
import {
  LayoutDashboard,
  FolderKanban,
  Map,
  BarChart3,
  ShieldCheck,
  Globe,
  FilePlus2,
  Eye,
  ClipboardCheck,
  Lock,
  LogOut,
} from 'lucide-react';
import { RoleSwitcher } from './RoleSwitcher';
import { useActiveUser, getTabsForRole, AllowedTab } from '../hooks/useActiveUser';
import { isRoleSimulatorEnabled, logoutToGuest } from '../api/client';

export type NavigationTab = AllowedTab | 'detail';

interface NavbarProps {
  currentTab: NavigationTab;
  onSelectTab: (tab: NavigationTab) => void;
  selectedProjectCode?: string | null;
}

export const Navbar: React.FC<NavbarProps> = ({ currentTab, onSelectTab, selectedProjectCode }) => {
  const user = useActiveUser();
  const allowedTabs = getTabsForRole(user.role);
  const isGuest = user.role === 'GUEST';

  const navItems: { id: AllowedTab; label: string; icon: React.ReactNode }[] = isGuest
    ? [
        { id: 'dashboard', label: 'Home', icon: <Globe className="h-3.5 w-3.5" /> },
        { id: 'projects', label: 'Public Works', icon: <FolderKanban className="h-3.5 w-3.5" /> },
        { id: 'map', label: 'GIS Map', icon: <Map className="h-3.5 w-3.5" /> },
        { id: 'jan_aavashyakta', label: 'Jan Aavashyakta', icon: <FilePlus2 className="h-3.5 w-3.5" /> },
        { id: 'observations', label: 'Ground Observations', icon: <Eye className="h-3.5 w-3.5" /> },
      ]
    : [
        { id: 'dashboard', label: 'Dashboard', icon: <LayoutDashboard className="h-3.5 w-3.5" /> },
        { id: 'projects', label: 'Projects & Dossiers', icon: <FolderKanban className="h-3.5 w-3.5" /> },
        { id: 'map', label: 'GIS Map', icon: <Map className="h-3.5 w-3.5" /> },
        { id: 'analytics', label: 'Analytics', icon: <BarChart3 className="h-3.5 w-3.5" /> },
        { id: 'citizen_queue', label: 'Citizen Queue', icon: <ClipboardCheck className="h-3.5 w-3.5" /> },
      ];

  const visibleItems = navItems.filter((item) => allowedTabs.includes(item.id));
  const simulatorAllowed = isRoleSimulatorEnabled();

  return (
    <header className="border-b border-[#E5E1D7] bg-[#FFFFFF]/95 backdrop-blur px-4 md:px-6 py-3 sticky top-0 z-50 shadow-sm">
      <div className="flex items-center justify-between">
        {/* Brand & Title */}
        <div className="flex items-center space-x-3 lg:space-x-4 min-w-0">
          <div
            className="flex items-center space-x-3 cursor-pointer"
            onClick={() => onSelectTab('dashboard')}
            title="NIRIKSHAN Citizen Portal Home"
          >
            <div className="h-9 w-9 rounded-lg bg-[#315B48] flex items-center justify-center font-bold text-white shadow-sm text-base">
              नि
            </div>
            <div>
              <h1 className="text-lg font-bold tracking-tight text-[#343A35] flex items-center space-x-2">
                <span>NIRIKSHAN</span>
                <span className="text-[10px] font-semibold px-2 py-0.5 rounded bg-[#EBF1ED] text-[#315B48] border border-[#BCD2C4]">
                  {isGuest ? 'Citizen Portal' : 'RC-1'}
                </span>
              </h1>
              <p className="hidden sm:block text-[10px] text-[#5B635D]">
                {isGuest
                  ? 'Public Development Works • MoSPI Transparency Portal'
                  : 'AI-Powered MPLADS Verification Priority & Evidence Intelligence'}
              </p>
            </div>
          </div>

          {/* Desktop Navigation Tabs */}
          <nav className="hidden md:flex items-center space-x-1">
            {visibleItems.map((item) => (
              <button
                key={item.id}
                onClick={() => onSelectTab(item.id)}
                className={`flex items-center space-x-1.5 px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                  currentTab === item.id
                    ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                    : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#F2EFE9]'
                }`}
              >
                {item.icon}
                <span>{item.label}</span>
              </button>
            ))}

            {selectedProjectCode && allowedTabs.includes('projects') && (
              <button
                onClick={() => onSelectTab('detail')}
                className={`flex items-center space-x-1.5 px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                  currentTab === 'detail'
                    ? 'bg-[#FAF4EB] text-[#C18B45] border border-[#EAD7BC]'
                    : 'text-[#C18B45] hover:text-[#A87635] hover:bg-[#F2EFE9]'
                }`}
              >
                <span>{isGuest ? 'Project: ' : 'Dossier: '}{selectedProjectCode}</span>
              </button>
            )}
          </nav>
        </div>

        {/* Right: Public Badge + Government Login OR Authenticated Officer Identity */}
        <div className="flex items-center space-x-2 shrink-0">
          {isGuest ? (
            <>
              <div className="hidden xl:flex items-center space-x-1.5 text-[11px] font-semibold text-[#264839] bg-[#E8EFEA] px-2.5 py-1 rounded-lg border border-[#BCD2C4] whitespace-nowrap">
                <ShieldCheck className="h-3.5 w-3.5 text-[#315B48]" />
                <span>Citizen Portal (Read-Only)</span>
              </div>
              <button
                onClick={() => onSelectTab('gov_login')}
                className={`flex items-center space-x-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold border transition whitespace-nowrap ${
                  currentTab === 'gov_login'
                    ? 'bg-[#315B48] text-white border-[#315B48]'
                    : 'bg-[#FAF8F5] hover:bg-[#F2EFE9] text-[#343A35] border-[#E5E1D7]'
                }`}
              >
                <Lock className="h-3.5 w-3.5 text-[#315B48]" />
                <span>Government Login</span>
              </button>
            </>
          ) : (
            <>
              {simulatorAllowed ? (
                <RoleSwitcher />
              ) : (
                <div className="flex items-center space-x-2 bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-3 py-1.5 text-xs text-[#343A35]">
                  <ShieldCheck className="h-3.5 w-3.5 text-[#315B48]" />
                  <div className="text-left">
                    <div className="font-semibold leading-tight">{user.name}</div>
                    <div className="text-[10px] text-[#315B48] font-mono">{user.badge}</div>
                  </div>
                </div>
              )}
              <button
                onClick={() => {
                  logoutToGuest();
                  onSelectTab('dashboard');
                }}
                className="flex items-center space-x-1 px-2.5 py-1.5 rounded-lg text-xs font-semibold bg-[#FAF8F5] hover:bg-[#F9ECE8] text-[#874532] border border-[#E5E1D7] transition"
                title="Sign out to Public Citizen Portal"
              >
                <LogOut className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">Sign Out</span>
              </button>
            </>
          )}
        </div>
      </div>

      {/* Mobile Navigation Bar */}
      <nav className="flex md:hidden items-center space-x-1 mt-2.5 pt-2 border-t border-[#E5E1D7] overflow-x-auto">
        {visibleItems.map((item) => (
          <button
            key={item.id}
            onClick={() => onSelectTab(item.id)}
            className={`flex items-center space-x-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap transition-colors ${
              currentTab === item.id
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#F2EFE9]'
            }`}
          >
            {item.icon}
            <span>{item.label}</span>
          </button>
        ))}
      </nav>
    </header>
  );
};
