import React from 'react';
import s from './landing.module.css';

/** What the landing page's gadgets show. The store's four are the demo's own data; visitors are in thousands, Dec 1 to 10. */
const VISITORS = [2.1, 1.9, 2.4, 2.2, 2.6, 2.0, 2.3, 18.4, 21.7, 2.5];
const CHARGES = [['Website hosting', '120.00'], ['Content delivery', '35.00'], ['Backups', '15.00'], ['Extra servers', '84.50']];
const sale = (index) => index === 7 || index === 8;

export function Charges() {
  return (
    <ul className={s.charges}>
      {CHARGES.map(([name, amount], at) => (
        <li key={name} data-mark={at === 3 || undefined}><span>{name}</span><span>{amount}</span></li>
      ))}
    </ul>
  );
}

export function Slowdown() {
  return (
    <div className={s.slowdown}>
      <strong>31 h 28 min</strong>
      <div className={s.track}><i data-span /></div>
      <p><span data-mark>Dec 8, 09:12</span><span data-mark>Dec 9, 16:40</span></p>
    </div>
  );
}

export function Visitors() {
  return (
    <div className={s.visitors} role="img" aria-label="Visitors by day: about 2,000 on most days, 18,400 on Dec 8 and 21,700 on Dec 9">
      {VISITORS.map((count, at) => (
        <span key={at} data-hot={sale(at) || undefined}>
          <i data-bar style={{ '--share': Math.max(0.03, count / 21.7) }} />
          <b>{at + 1}</b>
        </span>
      ))}
    </div>
  );
}

export function Servers() {
  return (
    <ul className={s.servers}>
      {['Web server 3', 'Web server 4'].map((name) => (
        <li key={name}><span>{name}</span><em data-mark>Added Dec 8 to 9</em></li>
      ))}
    </ul>
  );
}

/** An example: checks that pass, and all there are, for each system an integration talks to. */
const CHECKS = [['Catalog', 14, 14], ['Payments', 12, 12], ['Shipping', 10, 10], ['Orders', 10, 12]];

export function Checks() {
  return (
    <ul className={s.checks}>
      {CHECKS.map(([name, pass, all]) => (
        <li key={name}>
          <span>{name}</span>
          <span data-mark={pass < all || undefined}>{pass} of {all}</span>
          <div className={s.meter}><i data-span style={{ width: `${(pass / all) * 100}%` }} /></div>
        </li>
      ))}
    </ul>
  );
}

export function Mismatch() {
  return (
    <div className={s.mismatch}>
      <dl>
        <dt>Your app expects</dt><dd><code>deliveryDate</code></dd>
        <dt>Orders sends</dt><dd><code data-mark>shipDate</code></dd>
        <dt>Who can fix it</dt><dd>Orders team</dd>
      </dl>
      <b className={s.act}>Message the Orders team</b>
    </div>
  );
}

/** The demo's food drive (VolunteerData.java): volunteers signed up, and needed, for each shift. */
const SHIFTS = [['8 am', 'Set up', 6, 6], ['10 am', 'Sorting', 8, 8], ['12 pm', 'Handing out', 6, 6], ['1 pm', 'Delivery', 2, 4]];

export function Shifts() {
  return (
    <ul className={s.shifts}>
      {SHIFTS.map(([time, name, have, need]) => (
        <li key={time}>
          <strong>{time}</strong><span>{name}</span>
          <div role="img" aria-label={`${have} of ${need} filled`}>
            {Array.from({ length: need }, (_, at) => <i key={at} data-dot data-open={at >= have || undefined} />)}
          </div>
        </li>
      ))}
    </ul>
  );
}

export function Filled() {
  return <p className={s.filled}><strong>22</strong> of 24 <span data-mark>2 drivers needed</span></p>;
}

export function Drivers() {
  return <ul className={s.drivers}>{['Dana', 'Luis', 'Mei'].map((name) => <li key={name}><span>{name}</span><em>Free at 1 pm</em></li>)}</ul>;
}
