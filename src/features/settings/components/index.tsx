import React, { useState, useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { GlassCard, GlassButton, GlassHeading } from '@knp-org/liquid-glass-ui';
import { MainLayout } from '@/app/layout/MainLayout';
import { SettingsTab } from '@/types/settings';
import { useAuth } from '@/features/auth';
import { LibrariesTab } from './LibrariesTab';
import { AccountTab } from './AccountTab';
import { UsersTab } from './UsersTab';
import { MetadataTab } from './MetadataTab';
import { TranscodingTab } from './TranscodingTab';
import { SystemTab } from './SystemTab';
import { PlayerTab } from './PlayerTab';

export const Settings: React.FC = () => {
    const location = useLocation();
    const { user } = useAuth();
    const isAdmin = user?.role === 'admin';
    // Libraries, metadata providers, transcoding and system are server-wide config;
    // the API rejects them for non-admins, so they aren't offered here either. What
    // is left for an ordinary user is their own account and player preferences.
    const isAdminTab = (tab: SettingsTab) =>
        tab === 'libraries' || tab === 'users' || tab === 'metadata' ||
        tab === 'transcoding' || tab === 'system';
    const allows = (tab: SettingsTab) => isAdmin || !isAdminTab(tab);

    const defaultTab: SettingsTab = isAdmin ? 'libraries' : 'account';
    const requestedTab = (location.state as any)?.tab as SettingsTab | undefined;
    const initialTab = requestedTab && allows(requestedTab) ? requestedTab : defaultTab;
    const [activeTab, setActiveTab] = useState<SettingsTab>(initialTab);

    useEffect(() => {
        const tab = (location.state as any)?.tab as SettingsTab | undefined;
        if (tab && allows(tab)) {
            setActiveTab(tab);
        }
    }, [location.state, isAdmin]);

    const renderTabButton = (tab: SettingsTab, label: string) => (
        <GlassButton
            variant={activeTab === tab ? 'primary' : 'ghost'}
            onClick={() => setActiveTab(tab)}
            className={`w-full text-left px-4 py-3 rounded-xl font-heading ${activeTab === tab
                ? ''
                : 'text-outline-variant hover:bg-white/5 hover:text-primary'
                }`}
        >
            {label}
        </GlassButton>
    );

    return (
        <MainLayout>
            <div className="flex flex-col md:flex-row h-full gap-4">
                {/* Settings Sidebar */}
                <div className="w-full md:w-64 flex-shrink-0">
                    <GlassCard className="h-full p-4 flex flex-col space-y-2">
                        <GlassHeading size="small" className="mb-4 px-2 font-heading">Settings</GlassHeading>
                        {isAdmin && renderTabButton('libraries', 'Library Management')}
                        {renderTabButton('account', 'Account Settings')}
                        {isAdmin && renderTabButton('users', 'User Management')}
                        {isAdmin && renderTabButton('metadata', 'Metadata')}
                        {isAdmin && renderTabButton('transcoding', 'Transcoding')}
                        {renderTabButton('player', 'Player')}
                        {isAdmin && renderTabButton('system', 'System')}
                    </GlassCard>
                </div>

                {/* Tab Content */}
                <div className="flex-1 min-w-0">
                    <GlassCard className="min-h-full py-6 px-8">
                        {activeTab === 'libraries' && isAdmin && <LibrariesTab />}
                        {activeTab === 'account' && <AccountTab />}
                        {activeTab === 'users' && isAdmin && <UsersTab />}
                        {activeTab === 'metadata' && isAdmin && <MetadataTab />}
                        {activeTab === 'transcoding' && isAdmin && <TranscodingTab />}
                        {activeTab === 'player' && <PlayerTab />}
                        {activeTab === 'system' && isAdmin && <SystemTab />}
                    </GlassCard>
                </div>
            </div>
        </MainLayout>
    );
};

export default Settings;
