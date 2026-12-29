'use strict'
// Le jeton reste en mémoire : fermer l'onglet ferme la session. Tout affichage passe par textContent, jamais par du HTML construit.
let session = null
const main = document.getElementById('main'), nav = document.getElementById('nav'), toastBox = document.getElementById('toast')
const h = (tag, props = {}, ...kids) => { const e = document.createElement(tag); for (const [k, v] of Object.entries(props)) k.startsWith('on') ? e.addEventListener(k.slice(2), v) : k in e && k !== 'list' ? e[k] = v : e.setAttribute(k, v); e.append(...kids.flat().filter(x => x != null)); return e }
let timer; const toast = m => { toastBox.textContent = m; clearTimeout(timer); timer = setTimeout(() => toastBox.textContent = '', 5000) }
async function api(path, method = 'GET', body, retry = true) {
  const r = await fetch('/v1' + path, { method, headers: { 'Accept-Language': 'fr', ...(body ? { 'Content-Type': 'application/json' } : {}), ...(session && !path.startsWith('/auth') ? { Authorization: 'Bearer ' + session.accessToken } : {}) }, body: body && JSON.stringify(body) }).catch(() => { throw new Error('Le serveur est injoignable.') })
  if (r.status === 401 && session && retry && !path.startsWith('/auth')) { try { session = await api('/auth/refresh', 'POST', { refreshToken: session.refreshToken }) } catch { logout(); throw new Error('Session expirée.') } return api(path, method, body, false) }
  if (r.status === 204) return null
  const data = await r.json().catch(() => null)
  if (!r.ok) throw new Error(data?.message ?? 'Erreur ' + r.status)
  return data
}
const act = f => async ev => { const b = ev?.currentTarget; if (b?.tagName === 'BUTTON') b.disabled = true; try { await f(ev) } catch (e) { toast(e.message) } finally { if (b?.tagName === 'BUTTON') b.disabled = false } }
const day = s => s ? new Date(s).toLocaleDateString('fr-FR') : 'Jamais'
const table = (heads, rows, empty = 'Aucun élément.') => rows.length ? h('div', { className: 'scroll' }, h('table', {}, h('thead', {}, h('tr', {}, heads.map(x => h('th', { scope: 'col' }, x)))), h('tbody', {}, rows.map(r => h('tr', {}, r.map(c => c instanceof HTMLTableCellElement ? c : h('td', {}, c ?? '')))))) ) : h('p', { className: 'soft' }, empty)
const show = (...k) => { main.replaceChildren(...k); main.focus({ preventScroll: true }); scrollTo(0, 0) }

const views = {
  overview: ['Vue générale', ['support', 'editor', 'admin'], async () => {
    const d = await api('/admin/overview'), c = d.counts, max = Math.max(1, ...d.activity.map(a => a.learners))
    const health = await fetch('/health').then(r => r.ok).catch(() => false)
    show(h('h1', {}, 'Vue générale'), h('p', {}, h('span', { className: 'state ' + (health ? 'ok' : 'ko') }, health ? 'Serveur et base de données opérationnels' : 'Base de données injoignable')),
      h('div', { className: 'stats' }, [['Comptes', c.users], ['Actifs sur 7 jours', c.active_week], ['Formule premium', c.premium], ['Leçons terminées', c.lessons_done], ['Certificats valides', c.certificates], ["Appels à l'assistant aujourd'hui", c.ai_today]].map(([l, v]) => h('div', { className: 'card' }, h('b', {}, String(v)), h('span', {}, l)))),
      h('h2', {}, 'Apprenants actifs par jour'), h('div', { className: 'card' }, h('div', { className: 'bars', role: 'img', 'aria-label': d.activity.map(a => day(a.day) + ' : ' + a.learners).join(', ') }, d.activity.map(a => { const i = h('i'); i.style.height = 100 * a.learners / max + 'px'; return h('div', {}, a.learners ? String(a.learners) : '', i, String(new Date(a.day).getDate())) }))),
      h('h2', {}, 'Niveaux estimés'), table(['Niveau', 'Apprenants'], d.levels.map(l => [l.level, l.learners]), 'Aucun test de positionnement synchronisé.'),
      h('h2', {}, 'Leçons les moins réussies'), table(['Leçon', 'Réponses', 'Réussite'], d.hardest.map(x => [x.topic, x.answers, x.success + ' %']), 'Il faut au moins vingt réponses par leçon.'))
  }],
  users: ['Utilisateurs', ['support', 'admin'], async (q = '', page = 0) => {
    const d = await api(`/admin/users?q=${encodeURIComponent(q)}&page=${page}`), edit = session.role === 'admin', input = h('input', { type: 'search', value: q, 'aria-label': 'Rechercher une adresse', placeholder: 'Adresse électronique' })
    const patch = (u, body, ask) => act(async () => { if (ask && !confirm(ask)) return views.users[2](q, page); await api('/admin/users/' + u.id, 'PATCH', body); toast('Modification enregistrée.'); await views.users[2](q, page) })
    const sel = (u, key, opts) => edit && u.id !== session.userId ? h('select', { 'aria-label': key + ' de ' + u.email, onchange: e => patch(u, { [key]: e.target.value }, key === 'role' ? `Donner le rôle ${e.target.selectedOptions[0].text} à ${u.email} ?` : null)() }, Object.entries(opts).map(([v, l]) => h('option', { value: v, selected: u[key] === v }, l))) : opts[u[key]]
    show(h('h1', {}, 'Utilisateurs'), h('form', { className: 'row', onsubmit: e => { e.preventDefault(); act(() => views.users[2](input.value))() } }, input, h('button', {}, 'Rechercher'), h('span', { className: 'soft' }, d.total + ' comptes')),
      table(['Adresse', 'Rôle', 'Formule', 'Inscription', 'Dernière visite', ''], d.rows.map(u => [u.email, sel(u, 'role', { learner: 'Apprenant', support: 'Assistance', editor: 'Rédaction', admin: 'Administration' }), sel(u, 'plan', { free: 'Gratuite', premium: 'Premium' }), day(u.created_at), day(u.last_seen_at), edit && u.id !== session.userId ? h('button', { onclick: patch(u, { disabled: !u.disabled }, u.disabled ? null : `Suspendre le compte ${u.email} ?`) }, u.disabled ? 'Réactiver' : 'Suspendre') : u.disabled ? 'Suspendu' : ''])),
      h('div', { className: 'row' }, h('button', { disabled: page === 0, onclick: act(() => views.users[2](q, page - 1)) }, 'Précédent'), h('button', { disabled: (page + 1) * 25 >= d.total, onclick: act(() => views.users[2](q, page + 1)) }, 'Suivant')))
  }],
  lessons: ['Leçons', ['editor', 'admin'], async () => {
    const d = await api('/admin/lessons')
    show(h('h1', {}, 'Leçons'), table(['Niveau', 'N°', 'Titre', 'Titre français', 'État', ''], d.map(l => [l.level, l.position, h('td', { className: 'wrap' }, l.title), h('td', { className: 'wrap' }, l.title_fr), l.published ? 'Publiée' : 'Mises à jour suspendues', h('button', { 'aria-label': 'Modifier ' + l.title, onclick: act(() => editLesson(l.id)) }, 'Modifier')])))
  }],
  vocabulary: ['Vocabulaire', ['editor', 'admin'], async (q = '') => {
    const d = await api('/admin/vocabulary?q=' + encodeURIComponent(q)), input = h('input', { type: 'search', value: q, 'aria-label': 'Rechercher un mot', placeholder: 'Mot anglais' })
    show(h('h1', {}, 'Vocabulaire'), h('form', { className: 'row', onsubmit: e => { e.preventDefault(); act(() => views.vocabulary[2](input.value))() } }, input, h('button', {}, 'Rechercher')), table(['Mot', 'Traduction', 'Domaine', 'Niveau', ''], d.map(w => [w.word, h('td', { className: 'wrap' }, w.fr), w.domain, w.level, h('button', { 'aria-label': 'Modifier ' + w.word, onclick: () => editWord(w, q) }, 'Modifier')])))
  }],
  certificates: ['Certificats', ['support', 'admin'], async () => {
    const d = await api('/admin/certificates')
    show(h('h1', {}, 'Certificats'), table(['Numéro', 'Titulaire', 'Parcours', 'Date', 'État'], d.map(c => [h('a', { href: '/verify/' + c.number }, c.number), c.holder, c.title, day(c.issued_at), c.revoked_at ? 'Révoqué' : session.role === 'admin' ? h('button', { onclick: act(async () => { if (!confirm(`Révoquer le certificat ${c.number} ? Cette action est définitive.`)) return; await api(`/admin/certificates/${c.number}/revoke`, 'POST', {}); await views.certificates[2]() }) }, 'Révoquer') : 'Valide'])))
  }],
  audit: ['Journal', ['admin'], async () => { const d = await api('/admin/audit'); show(h('h1', {}, "Journal d'administration"), table(['Date', 'Auteur', 'Action', 'Cible'], d.map(a => [new Date(a.at).toLocaleString('fr-FR'), a.actor ?? 'Console', a.action, a.target]))) }],
}
const field = (label, value, rows) => { const i = rows ? h('textarea', { rows, value }) : h('input', { value }); return [h('label', {}, label, i), i] }
async function editLesson(id) {
  const { lesson: l, published } = await api('/admin/lessons/' + id)
  const [a, title] = field('Titre anglais', l.title), [b, titleFr] = field('Titre français', l.titleFr), [c, goal] = field('Objectif', l.goal, 2), [d, en] = field('Explication en anglais', l.explanationEn, 6), [e, fr] = field('Explication en français', l.explanationFr, 6), [f, ex] = field('Exercices (JSON, vérifié avant enregistrement)', JSON.stringify(l.exercises, null, 2), 16)
  const pub = h('input', { type: 'checkbox', checked: published })
  show(h('h1', {}, l.title), h('form', { className: 'card', onsubmit: ev => { ev.preventDefault(); act(async () => { let list; try { list = JSON.parse(ex.value) } catch { throw new Error("Le JSON des exercices n'est pas valide.") } await api('/admin/lessons/' + id, 'PUT', { published: pub.checked, lesson: { ...l, title: title.value.trim(), titleFr: titleFr.value.trim(), goal: goal.value.trim(), explanationEn: en.value.trim(), explanationFr: fr.value.trim(), exercises: list } }); toast('Leçon enregistrée.'); await views.lessons[2]() })() } }, a, b, c, d, e, f, h('label', { className: 'check' }, pub, 'Envoyer cette version aux applications'), h('div', { className: 'row' }, h('button', { className: 'primary' }, 'Enregistrer'), h('button', { type: 'button', onclick: act(() => views.lessons[2]()) }, 'Annuler'))))
}
function editWord(w, q) {
  const [a, word] = field('Mot', w.word), [b, fr] = field('Traduction', w.fr), [c, ipa] = field('Phonétique', w.ipa), [d, def] = field('Définition en anglais', w.definition, 3), [e, ex] = field('Exemple', w.example, 2), [f, exFr] = field("Traduction de l'exemple", w.exampleFr, 2)
  show(h('h1', {}, w.word), h('form', { className: 'card', onsubmit: ev => { ev.preventDefault(); act(async () => { await api('/admin/vocabulary/' + encodeURIComponent(w.id), 'PUT', { ...w, word: word.value.trim(), fr: fr.value.trim(), ipa: ipa.value.trim(), definition: def.value.trim(), example: ex.value.trim(), exampleFr: exFr.value.trim() }); toast('Mot enregistré.'); await views.vocabulary[2](q) })() } }, a, b, c, d, e, f, h('div', { className: 'row' }, h('button', { className: 'primary' }, 'Enregistrer'), h('button', { type: 'button', onclick: act(() => views.vocabulary[2](q)) }, 'Annuler'))))
}
function logout() { if (session) api('/auth/logout', 'POST', { refreshToken: session.refreshToken }).catch(() => {}); session = null; login() }
function login() {
  document.getElementById('bar').hidden = true
  const email = h('input', { type: 'email', autocomplete: 'username', required: true }), pw = h('input', { type: 'password', autocomplete: 'current-password', required: true })
  show(h('form', { className: 'card login', onsubmit: e => { e.preventDefault(); act(async () => { const s = await api('/auth/login', 'POST', { email: email.value, password: pw.value }); if (s.role === 'learner') throw new Error("Ce compte n'a pas accès à l'administration."); session = s; start() })() } }, h('img', { src: '/admin/monogram.svg', alt: 'HBH', width: 64, height: 64 }), h('h1', {}, 'Administration'), h('label', {}, 'Adresse électronique', email), h('label', {}, 'Mot de passe', pw), h('button', { className: 'primary' }, 'Se connecter')))
}
function start() {
  document.getElementById('bar').hidden = false
  const mine = Object.entries(views).filter(([, v]) => v[1].includes(session.role))
  nav.replaceChildren(...mine.map(([k, v]) => h('button', { id: 'nav-' + k, onclick: ev => { nav.querySelectorAll('button').forEach(b => b.removeAttribute('aria-current')); ev.currentTarget.setAttribute('aria-current', 'page'); act(() => v[2]())() } }, v[0])))
  nav.firstChild.click()
}
document.getElementById('out').addEventListener('click', logout)
login()
