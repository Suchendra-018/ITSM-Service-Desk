const html = htm.bind(React.createElement), { useState, useEffect } = React;
const TYPES = { INC: 'Incidents', REQ: 'Service Requests', PRB: 'Problems', CHG: 'Change Requests' };
const PRI = ['Low', 'Medium', 'High', 'Critical'], ST = ['Open', 'In Progress', 'Resolved', 'Closed'], LV = ['Low', 'Medium', 'High'];
const priorityFor = (impact, urgency) => ({
  High: { High: 'Critical', Medium: 'High', Low: 'Medium' },
  Medium: { High: 'High', Medium: 'Medium', Low: 'Low' },
  Low: { High: 'Medium', Medium: 'Low', Low: 'Low' }
}[impact]?.[urgency]);
let me = null; try { me = JSON.parse(sessionStorage.getItem('me')); } catch (e) {}
const signIn = u => { u ? sessionStorage.setItem('me', JSON.stringify(u)) : sessionStorage.removeItem('me'); location.reload(); };

async function api(path, method = 'GET', body) {
  const r = await fetch('/api' + path, { method, body: body && JSON.stringify(body),
    headers: { 'Content-Type': 'application/json', ...(me && { Authorization: 'Bearer ' + me.token }) } });
  const t = await r.text(), d = t ? JSON.parse(t) : null;
  if (r.status === 401 && me) signIn(null);
  if (!r.ok) throw new Error(d?.message || 'Request failed');
  return d;
}
const opts = a => a.map(v => html`<option key=${v} value=${v}>${v || '-- none --'}</option>`);

function Login() {
  const [f, set] = useState({ username: '', password: '' }), [reg, setReg] = useState(false), [err, setErr] = useState('');
  const go = e => { e.preventDefault(); api('/auth/' + (reg ? 'register' : 'login'), 'POST', f).then(signIn).catch(x => setErr(x.message)); };
  return html`<form class="login" onSubmit=${go}><div class="brand dark">service<span>now</span></div><h2>${reg ? 'Create account' : 'Sign in'}</h2>
    ${['username', 'password'].map(k => html`<label key=${k}>${k === 'username' ? 'Username' : 'Password'}<input type=${k === 'password' ? k : 'text'} required value=${f[k]} onChange=${e => set({ ...f, [k]: e.target.value })}/></label>`)}
    <div class="err">${err}</div><div class="bar"><button class="go">${reg ? 'Sign up' : 'Sign in'}</button>
    <a onClick=${() => { setReg(!reg); setErr(''); }}>${reg ? 'I have an account' : 'Sign up'}</a></div></form>`;
}

function Form({ ticket, type, users, done }) {
  const admin = me.role === 'ADMIN', emp = me.role === 'EMPLOYEE', isNew = !ticket.id;
  const userEdit = admin || (me.role === 'USER' && (isNew || ticket.status === 'Open'));
  const staff = admin || (emp && ticket.status !== 'Closed');
  const [f, set] = useState(ticket), [changed, setChanged] = useState({}), [tab, setTab] = useState('Notes'), [err, setErr] = useState('');
  const put = k => e => {
    const value = e.target.value, updates = { [k]: value };
    if (k === 'impact' || k === 'urgency') {
      const priority = priorityFor(k === 'impact' ? value : f.impact, k === 'urgency' ? value : f.urgency);
      if (priority) updates.priority = priority;
    }
    set({ ...f, ...updates });
    setChanged({ ...changed, ...updates });
  };
  const field = (label, k, can, list, tag = 'input') => html`<label>${label}
    ${list ? html`<select disabled=${!can} value=${f[k] || ''} onChange=${put(k)}>${opts(['', ...list])}</select>`
      : html`<${tag} disabled=${!can} rows="4" value=${f[k] || ''} onChange=${put(k)}/>`}</label>`;
  const run = p => p.then(done).catch(x => setErr(x.message));
  const save = () => run(isNew ? (f.title || '').trim() ? api('/tickets', 'POST', { ...changed, type, ticketNo: f.ticketNo }) : Promise.reject(new Error('Short description is required')) : api('/tickets/' + f.id, 'PUT', changed));
  const resolve = async () => { try {
    const { resolution, status, ...rest } = changed;
    if (Object.keys(rest).length) await api('/tickets/' + f.id, 'PUT', rest);
    await run(api(`/tickets/${f.id}/resolve`, 'POST', { resolution: f.resolution }));
  } catch (x) { setErr(x.message); } };
  return html`<div><div class="bar"><h2>${isNew ? 'New ' + TYPES[type].slice(0, -1) : f.ticketNo}</h2><span class="grow"></span><button onClick=${() => done()}>Cancel</button>
    ${(userEdit || staff) && html`<button class="go" onClick=${save}>${isNew ? 'Save' : 'Update'}</button>`}
    ${!isNew && staff && html`<button onClick=${resolve}>Resolve</button>`}
    ${!isNew && admin && html`<button class="del" onClick=${() => confirm('Delete this ticket?') && run(api('/tickets/' + f.id, 'DELETE'))}>Delete</button>`}</div>
    <div class="err">${err}</div><h3>Ticket information</h3><div class="grid">
    <div><label>Number<input disabled readOnly value=${f.ticketNo}/></label>${field('Caller', 'caller', userEdit)}${field('Category', 'category', userEdit)}${field('Subcategory', 'subcategory', userEdit)}${field('Contact type', 'contactType', userEdit, ['Phone', 'Email', 'Self-service', 'Walk-in'])}
    <label>Created by<input disabled value=${f.createdBy || me.username}/></label><label>Created<input disabled value=${f.createdAt ? new Date(f.createdAt).toLocaleString() : ''}/></label></div>
    <div>${field('State', 'status', staff && !isNew, ST)}${field('Impact', 'impact', userEdit, LV)}${field('Urgency', 'urgency', userEdit, LV)}${field('Priority (automatic; editable)', 'priority', userEdit, PRI)}${field('Assignment group', 'assignmentGroup', admin)}
    ${admin ? field('Assigned to', 'assignedTo', true, users.filter(u => u.role === 'EMPLOYEE' && u.enabled).map(u => u.username)) : field('Assigned to', 'assignedTo', false)}</div></div>
    <h3>Details</h3>${field('Short description *', 'title', userEdit)}${field('Description', 'description', userEdit, null, 'textarea')}
    <div class="bar">${['Notes', 'Related Records', 'Resolution Information'].map(t => html`<button key=${t} class=${tab === t ? 'go' : ''} onClick=${() => setTab(t)}>${t}</button>`)}</div>
    ${tab === 'Notes' ? (me.role === 'USER' ? html`<p>Work notes are visible to staff only.</p>` : html`<div>${!isNew || admin ? field('Add work note', 'workNote', staff, null, 'textarea') : null}<pre style=${{ whiteSpace: 'pre-wrap' }}>${f.workNotes}</pre></div>`)
      : tab === 'Related Records' ? field('Related ticket numbers', 'related', staff)
      : field('Resolution notes', 'resolution', staff, null, 'textarea')}</div>`;
}

function Users({ users, reload }) {
  const [f, set] = useState({ username: '', password: '', role: 'EMPLOYEE' }), [err, setErr] = useState('');
  const run = p => p.then(() => { setErr(''); reload(); }).catch(x => setErr(x.message));
  const roles = ['ADMIN', 'EMPLOYEE', 'USER'];
  return html`<div><h2>Manage users</h2><div class="bar">
    <input placeholder="Username" value=${f.username} onChange=${e => set({ ...f, username: e.target.value })}/>
    <input type="password" placeholder="Password (8+)" value=${f.password} onChange=${e => set({ ...f, password: e.target.value })}/>
    <select value=${f.role} onChange=${e => set({ ...f, role: e.target.value })}>${opts(roles)}</select>
    <button class="go" onClick=${() => run(api('/users', 'POST', f))}>Add user</button></div><div class="err">${err}</div>
    <table><thead><tr><th>Username</th><th>Role</th><th>Access</th></tr></thead><tbody>${users.map(u => html`<tr key=${u.id}><td>${u.username}</td>
    <td><select value=${u.role} disabled=${u.username === me.username} onChange=${e => run(api('/users/' + u.id, 'PUT', { role: e.target.value }))}>${opts(roles)}</select></td>
    <td><button disabled=${u.username === me.username} onClick=${() => run(api('/users/' + u.id, 'PUT', { enabled: !u.enabled }))}>${u.enabled ? 'Deactivate' : 'Activate'}</button></td></tr>`)}</tbody></table></div>`;
}

const PATHS = { dash: '/dashboard', INC: '/incidents', REQ: '/service-requests', PRB: '/problems', CHG: '/change-requests', mine: '/my-tickets', assigned: '/assigned', users: '/users' };
const DESC = { INC: 'Restore service after unplanned interruptions.', REQ: 'Requests for access, equipment and services.', PRB: 'Root causes behind recurring incidents.', CHG: 'Planned changes to systems and services.', mine: 'Tickets you created.', assigned: 'Tickets assigned to you.' };
const ICONS = { dash: 'M3 3h8v8H3zM13 3h8v8h-8zM3 13h8v8H3zM13 13h8v8h-8z', INC: 'M12 3 2 21h20zM12 10v5M12 18v.5', REQ: 'M4 5h16v14H4zM8 10h8M8 14h5', PRB: 'M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14M16 16l5 5', CHG: 'M4 8h14l-4-4M20 16H6l4 4', mine: 'M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8M4 21c1-8 15-8 16 0', assigned: 'M4 12l5 5L20 6', users: 'M9 5a3 3 0 1 0 0 6 3 3 0 0 0 0-6M3 20c0-7 12-7 12 0M17 8v6M14 11h6' };
const Icon = ({ k }) => html`<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8"><path d=${ICONS[k]}/></svg>`;
const route = () => Object.keys(PATHS).find(k => PATHS[k] === location.pathname) || 'dash';
const navigate = k => history.pushState(null, '', PATHS[k]);

function App() {
  const [page, setPage] = useState(route), [list, setList] = useState([]), [users, setUsers] = useState([]), [open, setOpen] = useState(null);
  const [f, setF] = useState({ q: '', status: '', priority: '' }), [err, setErr] = useState(''), [msg, setMsg] = useState(''), [tick, setTick] = useState(0);
  const reload = () => setTick(t => t + 1), clear = () => { setOpen(null); setF({ q: '', status: '', priority: '' }); };
  useEffect(() => { const back = () => { setPage(route()); clear(); }; addEventListener('popstate', back); return () => removeEventListener('popstate', back); }, []);
  useEffect(() => { if (me.role === 'ADMIN') api('/users').then(setUsers).catch(x => setErr(x.message)); }, [tick]);
  useEffect(() => {
    let live = true;
    const p = page === 'dash' ? {} : { ...f, type: TYPES[page] ? page : '', scope: ['mine', 'assigned'].includes(page) ? page : '' };
    api('/tickets?' + new URLSearchParams(p)).then(d => live && (setList(d), setErr(''))).catch(x => live && setErr(x.message));
    return () => { live = false; };
  }, [page, f, tick]);
  const nav = [['dash', 'Dashboard'], ...Object.entries(TYPES), ['mine', 'My Tickets'], ['assigned', 'Assigned to Me'], ...(me.role === 'ADMIN' ? [['users', 'Users']] : [])];
  const go = k => { navigate(k); setPage(k); setMsg(''); clear(); };
  const create = () => api('/tickets/next-number?type=' + page, 'POST').then(n => { setMsg(''); setOpen({ ...n, status: 'Open', priority: 'Medium', caller: me.username }); }).catch(x => setErr(x.message));
  const done = r => { if (r?.ticketNo) setMsg(`${r.ticketNo} ${open.id ? 'updated' : 'created'} successfully.`); setOpen(null); reload(); };
  const remove = t => confirm('Delete ' + t.ticketNo + '?') && api('/tickets/' + t.id, 'DELETE').then(() => { setMsg(t.ticketNo + ' deleted.'); reload(); }).catch(x => setErr(x.message));
  const table = (rows, full) => html`<div class="card scroll"><table><thead><tr>${['Ticket number', 'Short description', ...(full ? [] : ['Type']), 'Priority', 'Status', ...(full ? ['Created by', 'Assigned to'] : []), 'Created date', ...(full ? ['Actions'] : [])].map(h => html`<th key=${h}>${h}</th>`)}</tr></thead><tbody>
    ${rows.map(t => html`<tr key=${t.id}><td><a onClick=${() => setOpen(t)}>${t.ticketNo}</a></td><td>${t.title}</td>${!full && html`<td>${TYPES[t.type]}</td>`}<td><span class=${'tag ' + t.priority}>${t.priority}</span></td><td>${t.status}</td>
      ${full && html`<td>${t.createdBy}</td><td>${t.assignedTo || 'Unassigned'}</td>`}<td>${new Date(t.createdAt).toLocaleDateString()}</td>
      ${full && html`<td><button onClick=${() => setOpen(t)}>Open</button> ${me.role === 'ADMIN' && html`<button class="del" onClick=${() => remove(t)}>Delete</button>`}</td>`}</tr>`)}</tbody></table>
    ${!rows.length && html`<p class="empty">No tickets to show.</p>`}</div>`;
  let body;
  if (open) body = html`<div class="card pad"><${Form} key=${open.id || open.ticketNo} ticket=${open} type=${open.type || page} users=${users} done=${done}/></div>`;
  else if (page === 'users' && me.role === 'ADMIN') body = html`<${Users} users=${users} reload=${reload}/>`;
  else if (page === 'dash' || page === 'users') body = html`<div><h2>Dashboard</h2><div class="cards">${Object.entries(TYPES).map(([k, n]) => html`<button key=${k} class=${'card stat ' + k} onClick=${() => go(k)}><${Icon} k=${k}/><span>${n}</span><b>${list.filter(t => t.type === k).length}</b></button>`)}</div>
    <h3>Recent tickets</h3>${table([...list].sort((a, b) => b.id - a.id).slice(0, 8))}</div>`;
  else body = html`<div><div class="bar"><div><h2>${nav.find(n => n[0] === page)[1]}</h2><p>${DESC[page]}</p></div><span class="grow"></span>
    ${TYPES[page] && me.role !== 'EMPLOYEE' && html`<button class="go" onClick=${create}>New</button>`}</div><div class="bar">
    <input placeholder="Search tickets" value=${f.q} onChange=${e => setF({ ...f, q: e.target.value })}/>
    ${[['status', 'All statuses', ST], ['priority', 'All priorities', PRI]].map(([k, n, a]) => html`<select key=${k} value=${f[k]} onChange=${e => setF({ ...f, [k]: e.target.value })}><option value="">${n}</option>${opts(a)}</select>`)}</div>${table(list, true)}</div>`;
  return html`<div><header><div class="brand">service<span>now</span></div><span>${me.username}, ${me.role} <button onClick=${() => signIn(null)}>Logout</button></span></header>
    <div class="wrap"><nav>${nav.map(([k, n]) => html`<button key=${k} class=${page === k ? 'on' : ''} onClick=${() => go(k)}><${Icon} k=${k}/>${n}</button>`)}</nav>
    <main>${msg && html`<div class="ok">${msg}</div>`}<div class="err">${err}</div>${body}</main></div></div>`;
}
ReactDOM.createRoot(document.getElementById('root')).render(me ? html`<${App}/>` : html`<${Login}/>`);
