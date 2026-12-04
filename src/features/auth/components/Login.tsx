import React, { useState, useEffect } from 'react';
import {
    GlassAlert,
    GlassButton,
    GlassCard,
    GlassHeading,
    GlassInput,
    GlassText,
    IconCpu,
    IconEye,
    IconEyeOff,
    IconServer
} from '@knp-org/liquid-glass-ui';
import { useAuth } from '../AuthContext';
import { usePlatform } from '@/shared/hooks/usePlatform';
import { ApiError } from '@/shared/api';
import { authService } from '@/services';
import { Logo } from '@/shared/ui/Logo';

export const Login: React.FC = () => {
    const { login } = useAuth();
    const { isTauri } = usePlatform();
    // First run: no users exist yet, so this screen creates the initial admin.
    const [needsSetup, setNeedsSetup] = useState(false);
    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [showPassword, setShowPassword] = useState(false);
    const [serverUrl, setServerUrl] = useState('');
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        if (isTauri) {
            const saved = localStorage.getItem('server_url');
            if (saved) setServerUrl(saved);
        }
    }, [isTauri]);

    // Ask the server whether it still needs its first (admin) user.
    useEffect(() => {
        authService.setupStatus()
            .then((s) => setNeedsSetup(s.needs_setup))
            .catch(() => setNeedsSetup(false));
    }, [serverUrl]);

    const handleServerUrlChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        const val = e.target.value;
        setServerUrl(val);
        localStorage.setItem('server_url', val);
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setLoading(true);

        try {
            // Setup creates the first admin; both setup and login return the user + token.
            const user = needsSetup
                ? await authService.setup(username, password)
                : await authService.login(username, password);
            if (user.token) {
                localStorage.setItem('auth_token', user.token);
            }
            login(user as any);
        } catch (err) {
            if (err instanceof ApiError) {
                setError(err.message || 'Authentication failed');
            } else {
                setError('Connection error');
            }
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="min-h-screen flex items-center justify-center bg-background relative overflow-hidden font-body">
            {/* Background Effects - Soft light orbs in an obsidian void */}
            <div className="absolute top-1/4 left-1/4 w-96 h-96 bg-white/5 rounded-full blur-[120px] mix-blend-screen pointer-events-none" />
            <div className="absolute bottom-1/4 right-1/4 w-96 h-96 bg-white/5 rounded-full blur-[120px] mix-blend-screen pointer-events-none" />

            <GlassCard className="relative z-10 w-full max-w-md p-8 rounded-3xl animate-fade-in">
                <div className="text-center mb-8">
                    <GlassCard className="inline-flex items-center justify-center w-16 h-16 p-0 rounded-2xl mb-4">
                        <Logo size={40} className="text-white drop-shadow-[0_0_10px_rgba(255,255,255,0.5)]" />
                    </GlassCard>
                    <GlassHeading as="h1" size="medium" className="mb-2">Vortex</GlassHeading>
                    <div className="flex items-center justify-center gap-2 text-outline-variant text-xs font-semibold tracking-wider uppercase font-label">
                        <IconCpu size={14} />
                        <span>{needsSetup ? 'First-Run Setup' : 'Secure Streaming'}</span>
                    </div>
                </div>

                {isTauri && (
                    <div className="mb-6 animate-fade-in">
                        <div className="relative">
                            <GlassInput
                                label="Server URL"
                                type="url"
                                value={serverUrl}
                                onChange={handleServerUrlChange}
                                placeholder="http://192.168.1.50:3000"
                            />
                            <IconServer size={18} className="absolute right-4 bottom-3.5 text-gray-500" />
                        </div>
                        <GlassText variant="muted" className="text-xs mt-2">Enter the address of your Vortex Server.</GlassText>
                    </div>
                )}

                <form onSubmit={handleSubmit} className="space-y-6">
                    <GlassInput
                        label="Username"
                        type="text"
                        value={username}
                        onChange={(e) => setUsername(e.target.value)}
                        placeholder="Enter username"
                        required
                    />

                    <div className="flex flex-col gap-2">
                        <label htmlFor="password" className="text-muted">Password</label>
                        <div className="relative">
                            <GlassInput
                                id="password"
                                type={showPassword ? 'text' : 'password'}
                                value={password}
                                onChange={(e) => setPassword(e.target.value)}
                                className="pr-12"
                                placeholder="••••••••"
                                required
                            />
                            <GlassButton
                                type="button"
                                variant="ghost"
                                size="sm"
                                shape="circle"
                                onClick={() => setShowPassword(!showPassword)}
                                className="absolute right-2 top-1/2 -translate-y-1/2 text-gray-500 hover:text-white cursor-pointer"
                                aria-label={showPassword ? 'Hide password' : 'Show password'}
                            >
                                {showPassword ? <IconEyeOff size={18} /> : <IconEye size={18} />}
                            </GlassButton>
                        </div>
                    </div>

                    {error && (
                        <GlassAlert variant={error.includes('successful') ? 'success' : 'error'}>
                            {error}
                        </GlassAlert>
                    )}

                    <GlassButton
                        type="submit"
                        variant="primary"
                        size="lg"
                        disabled={loading}
                        className="w-full rounded-xl"
                    >
                        {loading ? 'Processing...' : (needsSetup ? 'Create Admin Account' : 'Sign In')}
                    </GlassButton>
                </form>

                {needsSetup && (
                    <GlassText variant="muted" className="mt-6 text-center text-xs">
                        No users exist yet — this creates the administrator account.
                        New users are added later from Settings.
                    </GlassText>
                )}
            </GlassCard>
        </div>
    );
};
