import { useEffect, useState } from 'react';
import Button from '@mui/material/Button';
import Table from '@mui/material/Table';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import TableRow from '@mui/material/TableRow';
import TextField from '@mui/material/TextField';
import Tooltip from '@mui/material/Tooltip';
import {
  canConfigure,
  canUnregister,
  contributionSummary,
  lifecycleSteps,
  ProblemError,
  settingsChanges,
  type CapabilityConfiguration,
  type CapabilityResource,
  type LifecycleRelation,
  type Problem,
} from '@armature/core';
import { syncController } from 'src/app/board/sync-controller';
import { ConfirmDialog } from '../../shared/confirm-dialog/ConfirmDialog';
import { DynamicForm } from '../../dynamic-form/DynamicForm';
import { ErrorPresenter } from '../../shared/error-presenter/ErrorPresenter';
import type { IPropertyPage } from '../../gadgets/common/gadget-common/gadget-base/gadget.model';
import '../Configuration.css';
import './TabCapabilities.css';

/** A refusal as a problem, so `ErrorPresenter` can draw it; anything else as a plain one. */
function problemOf(error: unknown, title: string): Problem {
  return error instanceof ProblemError ? error.problem : { type: 'about:blank', title, status: 0, detail: String(error) };
}

/** A capability's settings as one page of the dynamic form. */
function settingsPage(configuration: CapabilityConfiguration): IPropertyPage[] {
  return [
    {
      displayName: configuration.title,
      groupId: 'settings',
      position: 0,
      properties: configuration.properties as unknown as IPropertyPage['properties'],
    },
  ];
}

/**
 * The Capabilities tab (INC-06e): every registered capability with its state and what it adds, a button
 * for each lifecycle step its links offer, its settings in the dynamic form, and a form to register a
 * manifest. Nothing here knows a capability by name; what may be done comes from the links.
 */
export function TabCapabilities() {
  const [capabilities, setCapabilities] = useState<CapabilityResource[] | undefined>(undefined);
  const [problem, setProblem] = useState<{ problem: Problem; subject: string } | undefined>(undefined);
  const [manifest, setManifest] = useState('');
  const [settings, setSettings] = useState<{ capability: CapabilityResource; configuration: CapabilityConfiguration } | undefined>(undefined);
  const [removing, setRemoving] = useState<CapabilityResource | undefined>(undefined);
  const [message, setMessage] = useState('');
  const [canRegister, setCanRegister] = useState(false);
  const signedIn = syncController.signedIn;

  async function load() {
    try {
      // The Register form shows only when the list offers arm:register (SPEC-INC-10, 10c), never from a role.
      const catalog = await syncController.capabilities().catalog();
      setCapabilities(catalog.capabilities);
      setCanRegister(catalog.canRegister);
    } catch (error) {
      setCapabilities([]);
      setProblem({ problem: problemOf(error, 'The capabilities could not be read'), subject: 'Capabilities' });
    }
  }

  useEffect(() => {
    if (signedIn) void load();
  }, [signedIn]);

  function replace(changed: CapabilityResource) {
    setCapabilities((current) => (current ?? []).map((each) => (each.id === changed.id ? changed : each)));
  }

  async function follow(capability: CapabilityResource, relation: LifecycleRelation) {
    try {
      const changed = await syncController.capabilities().follow(capability, relation);
      replace(changed);
      setMessage(`${changed.displayName} is ${changed.state.toLowerCase()}.`);
    } catch (error) {
      setProblem({ problem: problemOf(error, 'That did not work'), subject: capability.displayName });
    }
  }

  async function register() {
    let parsed: unknown;
    try {
      parsed = JSON.parse(manifest);
    } catch {
      setProblem({
        problem: { type: 'about:blank', title: 'The manifest is not JSON', status: 0, detail: 'Paste the whole manifest.json.' },
        subject: 'Register a capability',
      });
      return;
    }
    try {
      const created = await syncController.capabilities().register(parsed);
      setCapabilities((current) => [...(current ?? []).filter((each) => each.id !== created.id), created]);
      setManifest('');
      setMessage(`${created.displayName} is registered.`);
    } catch (error) {
      setProblem({ problem: problemOf(error, 'The manifest was not registered'), subject: 'Register a capability' });
    }
  }

  async function openSettings(capability: CapabilityResource) {
    try {
      setSettings({ capability, configuration: await syncController.capabilities().configuration(capability) });
    } catch (error) {
      setProblem({ problem: problemOf(error, 'The settings could not be read'), subject: capability.displayName });
    }
  }

  async function saveSettings(valuesJson: string) {
    if (!settings) return;
    const changes = settingsChanges(settings.configuration, JSON.parse(valuesJson) as Record<string, unknown>);
    if (Object.keys(changes).length === 0) return;
    try {
      const configuration = await syncController.capabilities().configure(settings.capability, changes);
      setSettings({ capability: settings.capability, configuration });
    } catch (error) {
      setProblem({ problem: problemOf(error, 'The settings were not saved'), subject: settings.capability.displayName });
    }
  }

  async function confirmRemove() {
    const capability = removing;
    setRemoving(undefined);
    if (!capability) return;
    try {
      await syncController.capabilities().unregister(capability);
      setCapabilities((current) => (current ?? []).filter((each) => each.id !== capability.id));
      if (settings?.capability.id === capability.id) setSettings(undefined);
      setMessage(`${capability.displayName} is removed.`);
    } catch (error) {
      setProblem({ problem: problemOf(error, 'The capability was not removed'), subject: capability.displayName });
    }
  }

  if (!signedIn) {
    return <p className="capabilities-empty">Sign in to see and manage capabilities.</p>;
  }

  return (
    <div className="capabilities-tab">
      <div className="section-label">Registered capabilities</div>
      {capabilities === undefined ? (
        <p className="capabilities-empty">Loading…</p>
      ) : capabilities.length === 0 ? (
        <p className="capabilities-empty">No capabilities are registered.</p>
      ) : (
        <Table size="small" aria-label="Capabilities">
          <TableHead>
            <TableRow>
              <TableCell>Capability</TableCell>
              <TableCell>State</TableCell>
              <TableCell>Adds</TableCell>
              <TableCell align="right">Actions</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {capabilities.map((capability) => (
              <TableRow key={capability.id}>
                <TableCell>
                  <div className="capability-name">{capability.displayName}</div>
                  <div className="capability-meta">
                    {capability.id} {capability.version}, {capability.publisher}
                  </div>
                </TableCell>
                <TableCell>
                  <span className={`capability-state state-${capability.state.toLowerCase()}`}>{capability.state}</span>
                  {capability.failure && <div className="capability-meta">{capability.failure.detail ?? capability.failure.title}</div>}
                </TableCell>
                <TableCell>{contributionSummary(capability)}</TableCell>
                <TableCell align="right" className="capability-actions">
                  {lifecycleSteps(capability).map((step) => (
                    <Tooltip key={step.relation} title={step.title} describeChild>
                      <Button size="small" variant="outlined" aria-label={`${step.label} ${capability.displayName}`} onClick={() => void follow(capability, step.relation)}>
                        {step.label}
                      </Button>
                    </Tooltip>
                  ))}
                  {canConfigure(capability) && (
                    <Button size="small" variant="outlined" aria-label={`Settings for ${capability.displayName}`} onClick={() => void openSettings(capability)}>
                      Settings
                    </Button>
                  )}
                  {canUnregister(capability) && (
                    <Button size="small" variant="outlined" color="error" aria-label={`Remove ${capability.displayName}`} onClick={() => setRemoving(capability)}>
                      Remove
                    </Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
      {message && (
        <p className="capabilities-message" role="status" data-testid="capabilities-message">
          {message}
        </p>
      )}

      {settings && (
        <section className="capability-settings" aria-label={`Settings for ${settings.capability.displayName}`}>
          <div className="section-label">Settings: {settings.capability.displayName}</div>
          <DynamicForm
            key={settings.capability.id}
            propertyPages={settingsPage(settings.configuration)}
            instanceId={-1}
            gadgetTags={[]}
            onUpdateProperties={(json) => void saveSettings(json)}
          />
        </section>
      )}

      {canRegister && (
        <>
          <div className="section-label">Register a capability</div>
          <TextField
            label="Manifest"
            multiline
            minRows={6}
            fullWidth
            value={manifest}
            onChange={(event) => setManifest(event.target.value)}
            placeholder='{ "@type": "CapabilityManifest", "id": "weather", ... }'
            slotProps={{ htmlInput: { spellCheck: false, className: 'capability-manifest' } }}
          />
          <div className="form-actions">
            <Button variant="contained" color="primary" onClick={() => void register()} disabled={manifest.trim() === ''}>
              Register
            </Button>
          </div>
        </>
      )}

      <ErrorPresenter problem={problem?.problem} subject={problem?.subject} onClose={() => setProblem(undefined)} />
      <ConfirmDialog
        open={removing !== undefined}
        data={{ title: 'Remove capability', message: `Remove "${removing?.displayName ?? ''}" and everything it adds?`, confirmLabel: 'Remove' }}
        onConfirm={() => void confirmRemove()}
        onCancel={() => setRemoving(undefined)}
      />
    </div>
  );
}
