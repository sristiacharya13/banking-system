import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { gradient } from './ui.jsx';

const icons = {
  home: 'M3 11l9-8 9 8v10h-6v-6H9v6H3z',
  profile: 'M12 12a4 4 0 100-8 4 4 0 000 8zm-8 9a8 8 0 0116 0',
  transfer: 'M5 12h14M13 6l6 6-6 6',
  transactions: 'M7 7h13l-4-4M17 17H4l4 4',
  beneficiaries: 'M9 11a4 4 0 100-8 4 4 0 000 8zm-7 10a7 7 0 0114 0M19 8v6m-3-3h6',
  cards: 'M3 6h18v12H3zM3 10h18',
  menu: 'M4 6h16M4 12h16M4 18h16',
  bell: 'M6 16V11a6 6 0 0112 0v5l2 2H4zM10 21h4',
  logout: 'M9 21H5a2 2 0 01-2-2V5a2 2 0 012-2h4M16 17l5-5-5-5M21 12H9',
};

function Icon({ name }) {
  return (
    <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
      <path d={icons[name]} />
    </svg>
  );
}

export default function DashboardLayout({ items, view, onNavigate, userName, role, onSignOut, children }) {
  const [collapsed, setCollapsed] = useState(false);
  const [drawer, setDrawer] = useState(false);
  const [menu, setMenu] = useState(null);
  const [notes, setNotes] = useState([]);
  const isCustomer = items.some((i) => i.view === 'profile');

  useEffect(() => {
    if (!isCustomer) return;
    Promise.all([apiRequest('/api/cards/me'), apiRequest('/api/accounts/me')])
      .then(([cards, accounts]) => {
        const text = {
          ISSUED: 'is ready to activate',
          FROZEN: 'is frozen',
          REQUESTED: 'request is awaiting approval',
        };
        setNotes([
          ...cards.filter((c) => text[c.status]).map((c) => ({
            view: 'cards', text: `Card ${c.maskedNumber.slice(-4)} ${text[c.status]}`,
          })),
          ...accounts.filter((a) => a.status !== 'ACTIVE').map((a) => ({
            view: 'home', text: `Account ${a.accountNumber.slice(-4)} is ${a.status.toLowerCase()}`,
          })),
        ]);
      })
      .catch(() => setNotes([]));
  }, [isCustomer, view]);

  function go(target) {
    onNavigate(target);
    setDrawer(false);
    setMenu(null);
  }

  const title = view === 'home' ? 'Dashboard' : items.find((i) => i.view === view)?.label;
  const popup = 'absolute right-0 z-30 mt-2 w-64 rounded-2xl border border-white/10 bg-[#15151b] p-2 shadow-2xl';
  const option = 'block w-full rounded-xl px-3 py-2 text-left text-sm hover:bg-white/10';

  return (
    <div className="min-h-screen w-full bg-black text-left text-neutral-100">
      {drawer && <div className="fixed inset-0 z-30 bg-black/70 md:hidden" onClick={() => setDrawer(false)} />}

      <aside className={`fixed inset-y-0 left-0 z-40 flex flex-col border-r border-white/10 bg-[#0e0e12] p-3 transition-all md:translate-x-0 ${
        drawer ? 'translate-x-0' : '-translate-x-full'} ${collapsed ? 'w-60 md:w-20' : 'w-60'}`}>
        <div className="mb-6 flex h-12 items-center gap-3 px-2">
          <span className={`${gradient} flex h-9 w-9 shrink-0 items-center justify-center rounded-xl font-bold`}>C</span>
          <span className={`text-lg font-bold ${collapsed ? 'md:hidden' : ''}`}>Credora</span>
        </div>
        <nav className="flex flex-1 flex-col space-y-1">
          {items.map((i) => (
            <button key={i.view} title={i.label} onClick={() => go(i.view)}
              className={`flex w-full items-center gap-3 rounded-xl px-4 py-3 text-sm ${
                view === i.view ? 'bg-purple-600/30 text-white' : 'text-neutral-400 hover:bg-white/5'}`}>
              <Icon name={i.view} />
              <span className={collapsed ? 'md:hidden' : ''}>{i.label}</span>
            </button>
          ))}
          <button type="button" title="Logout" onClick={onSignOut}
            className="mt-auto flex w-full items-center gap-3 rounded-xl px-4 py-3 text-sm text-neutral-400 hover:bg-white/5 hover:text-white">
            <Icon name="logout" />
            <span className={collapsed ? 'md:hidden' : ''}>Logout</span>
          </button>
        </nav>
      </aside>

      <div className={`transition-all ${collapsed ? 'md:ml-20' : 'md:ml-60'}`}>
        <header className="sticky top-0 z-20 flex items-center gap-3 border-b border-white/10 bg-black/80 px-4 py-3 backdrop-blur md:px-8">
          <button aria-label="Open menu" className="md:hidden" onClick={() => setDrawer(true)}>
            <Icon name="menu" />
          </button>
          <button aria-label="Collapse sidebar" className="hidden md:block" onClick={() => setCollapsed(!collapsed)}>
            <Icon name="menu" />
          </button>
          <h1 className="text-xl font-semibold">{title}</h1>

          {menu && <div className="fixed inset-0 z-20" onClick={() => setMenu(null)} />}

          <div className="relative ml-auto">
            <button aria-label="Notifications" className="relative rounded-full bg-white/5 p-2.5"
              onClick={() => setMenu(menu === 'bell' ? null : 'bell')}>
              <Icon name="bell" />
              {notes.length > 0 && (
                <span className={`${gradient} absolute -right-1 -top-1 rounded-full px-1.5 text-xs`}>{notes.length}</span>
              )}
            </button>
            {menu === 'bell' && (
              <div className={popup}>
                {notes.length === 0 && <p className="p-3 text-sm text-neutral-400">You're all caught up.</p>}
                {notes.map((n) => (
                  <button key={n.text} className={option} onClick={() => go(n.view)}>{n.text}</button>
                ))}
              </div>
            )}
          </div>

          <div className="relative">
            <button aria-label="Profile menu" onClick={() => setMenu(menu === 'profile' ? null : 'profile')}
              className={`${gradient} h-10 w-10 rounded-full font-semibold uppercase`}>
              {userName[0]}
            </button>
            {menu === 'profile' && (
              <div className={popup}>
                <div className="border-b border-white/10 px-3 py-2">
                  <p className="font-medium">{userName}</p>
                  <p className="text-xs text-neutral-400">{role}</p>
                </div>
                {isCustomer && <button className={option} onClick={() => go('profile')}>My profile</button>}
              </div>
            )}
          </div>
        </header>

        <main className="p-4 md:p-8">{children}</main>
      </div>
    </div>
  );
}