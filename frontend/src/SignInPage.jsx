import React from 'react';
import { ShieldCheck, Lock, CheckCircle2, Zap } from 'lucide-react';

const Card = ({ bg, rot, translate, num, name, exp, type }) => (
  <div className={`w-[285px] sm:w-[340px] h-[175px] sm:h-[210px] rounded-2xl bg-gradient-to-br ${bg} p-5 sm:p-6 flex flex-col justify-between shadow-2xl transform ${rot} ${translate} absolute z-10 border border-white/20`}>
    <div className="flex justify-between items-start">
      <div className="w-10 h-7 bg-gradient-to-br from-yellow-200 to-yellow-500 rounded-md opacity-90"></div>
      <span className="text-sm font-black italic text-white">{type}</span>
    </div>
    <div className="text-base sm:text-lg font-mono tracking-[0.25em] font-semibold text-white/95">{num}</div>
    <div className="flex justify-between items-end text-left">
      <div><p className="text-[10px] uppercase text-white/70">Cardholder</p><p className="text-xs sm:text-sm font-semibold">{name}</p></div>
      <div><p className="text-[10px] uppercase text-white/70">Expires</p><p className="text-xs sm:text-sm font-semibold">{exp}</p></div>
    </div>
  </div>
);

export default function SignInPage({ denied }) {
  return (
    <div className="fixed inset-0 w-screen h-screen bg-[#07080c] bg-[radial-gradient(circle_at_20%_20%,rgba(139,92,246,0.15)_0%,transparent_40%),radial-gradient(circle_at_80%_80%,rgba(236,72,153,0.12)_0%,transparent_40%)] text-white font-sans flex flex-col items-center justify-between p-6 sm:p-12 overflow-y-auto z-[9999]">
      <div className="w-full max-w-4xl flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-purple-600 to-pink-500 flex items-center justify-center shadow-lg shadow-purple-500/30">
            <ShieldCheck className="w-6 h-6 text-white" />
          </div>
          <span className="text-xl font-bold tracking-tight text-white">Credora</span>
        </div>
        <div className="hidden sm:flex items-center gap-2 text-xs text-slate-400 bg-slate-900/80 px-3 py-1.5 rounded-full border border-slate-800">
          <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse"></span>
          Secure Enterprise Banking
        </div>
      </div>

      <div className="w-full max-w-2xl flex flex-col items-center text-center my-auto py-8">
        <div className="relative flex justify-center items-center h-56 sm:h-64 w-full mb-6">
          <Card bg="from-pink-500 via-purple-600 to-indigo-600 shadow-pink-500/20" rot="-rotate-6" translate="-translate-x-8 sm:-translate-x-14" num="•••• •••• •••• 4892" name="ALEXANDER WRIGHT" exp="12/28" type="VISA" />
          <Card bg="from-emerald-500 via-cyan-600 to-blue-600 shadow-emerald-500/20" rot="rotate-12" translate="translate-x-8 sm:translate-x-14" num="•••• •••• •••• 9014" name="ELENA ROSTOVA" exp="09/27" type="MC" />
        </div>

        <h1 className="text-3xl sm:text-5xl font-extrabold tracking-tight mb-4 bg-gradient-to-r from-white via-slate-100 to-slate-400 bg-clip-text text-transparent">
          Effortless Banking. Simplified.
        </h1>
        <p className="text-slate-400 text-sm sm:text-base max-w-lg mb-8 leading-relaxed">
          Experience next-generation financial management with bank-grade security, instant global transfers, and intelligent wealth insights.
        </p>

        {denied && (
          <div className="w-full max-w-md bg-red-950/50 border border-red-800/80 text-red-300 p-3.5 rounded-xl text-sm mb-6 text-center font-medium">
            This account is not authorised.
          </div>
        )}

        <div className="w-full max-w-sm flex flex-col items-center gap-4">
          <a href="/oauth2/authorization/google" className="w-full flex items-center justify-center gap-3 bg-white hover:bg-slate-100 text-slate-900 font-semibold py-4 px-6 rounded-xl shadow-lg shadow-black/20 hover:shadow-xl hover:scale-[1.01] transition-all duration-200 border border-slate-200 cursor-pointer">
            <svg className="w-5 h-5" viewBox="0 0 24 24"><path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.17z"/><path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.13 0-5.78-2.11-6.73-4.96H1.18v3.15C3.17 21.31 7.23 24 12 24z"/><path fill="#FBBC05" d="M5.27 14.24c-.25-.72-.38-1.49-.38-2.24s.13-1.52.38-2.24V6.61H1.18C.43 8.13 0 9.83 0 12s.43 3.87 1.18 5.39l4.09-3.15z"/><path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.23 0 3.17 2.69 1.18 6.61l4.09 3.15c.95-2.85 3.6-4.96 6.73-4.96z"/></svg>
            Sign in with Google
          </a>
          <div className="flex flex-wrap items-center justify-center gap-6 mt-6 text-xs text-slate-400 font-medium">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-400" /><span>OAuth2</span></div>
            <div className="flex items-center gap-2"><Lock className="w-4 h-4 text-purple-400" /><span>256-Bit SSL</span></div>
            <div className="flex items-center gap-2"><Zap className="w-4 h-4 text-amber-400" /><span>Instant</span></div>
          </div>
        </div>
      </div>

      <div className="w-full max-w-4xl text-center text-xs text-slate-500 py-4">
        By signing in, you agree to Credora's <a href="#" className="text-slate-400 underline hover:text-slate-300">Terms</a> & <a href="#" className="text-slate-400 underline hover:text-slate-300">Privacy Policy</a>.
      </div>
    </div>
  );
}
