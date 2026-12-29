import { useEffect, useRef, useState } from 'react';
import apiRequest from './api.js';
import { gradient } from './ui.jsx';

const suggestions = ['Show my cards', 'Freeze my card', 'Show pending beneficiaries', 'What is my balance?'];

export default function ChatBot({ onDone }) {
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [messages, setMessages] = useState([
    { from: 'bot', text: 'Ask me about your cards, beneficiaries, balance or transactions.' },
  ]);
  const end = useRef(null);
  const greeted=useRef(false);

  useEffect(() => {
    end.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, busy, open]);

  const add = (from, text, actions = []) =>
    setMessages((list) => [
      // older buttons are removed, so only the latest ones can be clicked
      ...list.map((m) => ({ ...m, actions: [] })),
      { from, text, actions },
    ]);

  async function ask(question) {
    if (!question.trim() || busy) return;
    add('user', question);
    setInput('');
    setBusy(true);
    try {
      const data = await apiRequest('/api/assistant', {
        method: 'POST',
        body: JSON.stringify({ question }),
      });
      //add('bot', data.answer, data.actions || []);
      let text=data.answer;
      if(greeted.current){
        text=text.replace(/^Hi [^\n]*,\n\n/, '');
      } else if(text.startsWith('Hi')){
        greeted.current=true;
      }
      add('bot',text,data.actions || []);
    } catch (e) {
      add('bot', e.message);
    }
    setBusy(false);
  }

  async function confirm(action) {
    if (action.warning && !window.confirm(action.warning)) return;
    setBusy(true);
    try {
      await apiRequest(action.url, {
        method: action.method,
        body: action.body ? JSON.stringify(action.body) : undefined,
      });
      add('bot', `Done: ${action.label}.`);
      onDone?.();
    } catch (e) {
      add('bot', e.message);
    }
    setBusy(false);
  }

  return (
    <div className="fixed bottom-5 right-5 z-50 flex flex-col items-end gap-3"
      onKeyDown={(e) => e.key === 'Escape' && setOpen(false)}>
      {open && (
        <div className="flex h-[32rem] max-h-[75vh] w-[calc(100vw-2.5rem)] flex-col overflow-hidden rounded-2xl border border-white/10 bg-[#0e0e12] text-neutral-100 shadow-2xl sm:w-96">
          <div className={`${gradient} flex items-center justify-between px-4 py-3`}>
            <span className="font-semibold">Banking assistant</span>
            <button aria-label="Close chat" onClick={() => setOpen(false)}>✕</button>
          </div>

          <div className="flex-1 space-y-3 overflow-y-auto p-4 text-sm">
            {messages.map((m, i) => (
              <div key={i} className={m.from === 'user' ? 'text-right' : ''}>
                <p className={`inline-block max-w-[85%] whitespace-pre-line rounded-2xl px-4 py-2 text-left ${
                  m.from === 'user' ? 'bg-purple-600' : 'bg-white/10'}`}>
                  {m.text}
                </p>
                {m.actions?.length > 0 && (
                  <div className="mt-2 flex flex-wrap gap-2">
                    {m.actions.map((a) => (
                      <button key={a.label} disabled={busy} onClick={() => confirm(a)}
                        className="rounded-full border border-purple-400 px-3 py-1.5 text-xs hover:bg-purple-600/30 disabled:opacity-50">
                        {a.label}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
            {busy && <p className="text-neutral-500">Thinking...</p>}
            <div ref={end} />
          </div>

          <div className="flex gap-2 overflow-x-auto px-3 pb-2">
            {suggestions.map((s) => (
              <button key={s} disabled={busy} onClick={() => ask(s)}
                className="whitespace-nowrap rounded-full bg-white/5 px-3 py-1.5 text-xs hover:bg-white/10">
                {s}
              </button>
            ))}
          </div>

          <form className="flex gap-2 border-t border-white/10 p-3"
            onSubmit={(e) => { e.preventDefault(); ask(input); }}>
            <input autoFocus value={input} maxLength={300} placeholder="Type your question"
              onChange={(e) => setInput(e.target.value)}
              className="min-w-0 flex-1 rounded-xl border border-white/10 bg-neutral-900 px-3 py-2 text-sm" />
            <button disabled={busy} className={`${gradient} rounded-xl px-4 text-sm disabled:opacity-50`}>
              Send
            </button>
          </form>
        </div>
      )}

      <button aria-label="Open banking assistant" onClick={() => setOpen(!open)}
        className={`${gradient} flex h-14 w-14 items-center justify-center rounded-full text-2xl shadow-lg`}>
        💬
      </button>
    </div>
  );
}