import { useEffect, useState } from 'react';
import type { BackendConnection } from '@armature/core';
import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import CardContent from '@mui/material/CardContent';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { useNavigate } from 'react-router-dom';
import { environment } from 'src/environments/environment';
import { authenticationService } from '../_authentication/authentication.service';
import { appConfigService } from '../app-config/app-config.service';
import { syncController } from '../board/sync-controller';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import './Login.css';

/**
 * Ported from armature-ui's LoginComponent. Since INC-01d3 it first looks for the backend: signed in
 * already goes straight to the boards, a backend that asks for sign in offers Armature's own sign in,
 * and with no backend (standalone) the demo login works as before.
 */
export function Login() {
  const navigate = useNavigate();
  const [connection, setConnection] = useState<BackendConnection>();
  const signInFailed = new URLSearchParams(window.location.search).has('error');

  useEffect(() => {
    void syncController.connect().then((found) => {
      if (found === 'signed-in') navigate('/home', { replace: true });
      else setConnection(found);
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('admin');
  const [showMessage, setShowMessage] = useState(false);

  function routeTo(path: string) {
    navigate(path);
  }

  function setDemoData(name: string, demoPassword: string) {
    const demoData = {
      message: 'authenticated',
      status: 'OK',
      user: { name: 'admin', roles: [{ authority: 'ROLE_ADMIN' }] },
    };
    sessionStorage.setItem('PRINCIPAL', JSON.stringify(demoData));
    sessionStorage.setItem(environment.sessionToken, 'Basic ' + btoa(`${name}:${demoPassword}`));
    routeTo('/home');
  }

  function authenticate(e: React.FormEvent) {
    e.preventDefault();
    if (!username) return;

    const user = { userName: username, password };

    if (environment.demo) {
      setDemoData('testuser', 'testpassword');
      return;
    }

    authenticationService.authenticate(user).subscribe({
      next: (answer: any) => {
        if (answer['status'] === 'OK') {
          sessionStorage.setItem(environment.sessionToken, 'Basic ' + btoa(`${user.userName}:${user.password}`));
          setShowMessage(false);
          sessionStorage.setItem('PRINCIPAL', JSON.stringify(answer));
          routeTo('/home');
        } else {
          sessionStorage.setItem('session', '');
          setShowMessage(true);
        }
      },
      error: () => {
        sessionStorage.setItem('session', '');
        setShowMessage(true);
      },
    });
  }

  return (
    <div className="login-page">
      <Card variant="outlined" className="login-card">
        <div className="login-brand">
          <img className="logo-on-light" src="/assets/images/logo.svg" alt="" width={56} height={56} />
          <img className="logo-on-dark" src="/assets/images/logo-light.svg" alt="" width={56} height={56} />
        </div>

        <Typography className="login-title">{appConfigService.appTitle}</Typography>
        {appConfigService.appSubtitle && <p className="login-tagline">{appConfigService.appSubtitle}</p>}
        <p className="login-subtitle">Sign in to continue</p>

        <CardContent>
          {connection === undefined && <p className="login-subtitle">Looking for the server…</p>}
          {connection === 'signed-out' && (
            <div className="login-actions">
              {signInFailed && (
                <div className="login-error">
                  <MatIcon>error_outline</MatIcon>
                  <span>Signing in did not finish. Please try again.</span>
                </div>
              )}
              <Button color="primary" variant="contained" onClick={() => syncController.signIn()}>
                Sign in
              </Button>
            </div>
          )}
          {(connection === 'standalone' || connection === 'offline') && (
          <form onSubmit={authenticate}>
            <TextField
              fullWidth
              variant="outlined"
              label="Username"
              required
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              className="login-field"
            />

            <TextField
              fullWidth
              variant="outlined"
              type="password"
              label="Password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="login-field"
            />

            {showMessage && (
              <div className="login-error">
                <MatIcon>error_outline</MatIcon>
                <span>Username or password is incorrect.</span>
              </div>
            )}

            <div className="login-actions">
              <Button type="submit" color="primary" variant="contained">
                Login
              </Button>
            </div>
          </form>
          )}
        </CardContent>
        <a className="login-help" href={environment.helpUrl} target="_blank" rel="noopener noreferrer">
          Help documentation
        </a>
      </Card>
    </div>
  );
}
