import { Component, EventEmitter, Input, OnInit, Output, ChangeDetectionStrategy, signal } from '@angular/core';
import type { BackendConnection } from '@armature/core';
import { SyncController } from '../board/sync-controller.service';
import { UntypedFormControl, UntypedFormGroup, FormsModule, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { environment } from 'src/environments/environment';
import { AuthenticationService } from '../_authentication/authentication.service';
import { AppConfigService } from '../app-config/app-config.service';
import { MatCard, MatCardTitle, MatCardContent } from '@angular/material/card';
import { MatIcon } from '@angular/material/icon';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatButton } from '@angular/material/button';

@Component({
    selector: 'app-login',
    templateUrl: './login.component.html',
    styleUrls: ['./login.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatCard, MatCardTitle, MatIcon, MatCardContent, FormsModule, ReactiveFormsModule, MatFormField, MatLabel, MatInput, MatButton]
})
/**
 * Since INC-01d4b it first looks for the backend, as the React host does: signed in already goes
 * straight to the boards, a backend that asks for sign in offers Armature's own sign in, and with no
 * backend (standalone) the demo login works as before.
 */
export class LoginComponent implements OnInit {
  readonly helpUrl = environment.helpUrl;
  showMessage = false;
  readonly connection = signal<BackendConnection | undefined>(undefined);
  readonly signInFailed = new URLSearchParams(window.location.search).has('error');
  form: UntypedFormGroup = new UntypedFormGroup({
    username: new UntypedFormControl('admin'),
    password: new UntypedFormControl('admin'),
  });
  constructor(
    private authenticationService: AuthenticationService,
    private router: Router,
    readonly syncController: SyncController,
    readonly appConfig: AppConfigService
  ) {}

  ngOnInit(): void {
    void this.syncController.sync.connect().then((found) => {
      if (found === 'signed-in') {
        // The toolbar's *checkPermissions still looks for the demo login's PRINCIPAL; a backend session
        // is a signed in person too. The directive goes when links decide what shows (INC-02).
        sessionStorage.setItem('PRINCIPAL', JSON.stringify({ status: 'OK', message: 'signed in through the backend' }));
        this.router.navigateByUrl('/home', { replaceUrl: true });
      } else {
        this.connection.set(found);
      }
    });
  }

  authenticate() {
    if (this.form.valid) {
      let user = {
        userName: this.form.get('username')?.value,
        password: this.form.get('password')?.value,
      };

      if (environment.demo === true) {
        this.setDemoData('testuser', 'testpassword');
        return;
      }

      this.authenticationService.authenticate(user).subscribe({
        next: (answer: any) => {

          if (answer['status'] === 'OK') {
           
          
            //TODO: change this to session key
            sessionStorage.setItem(
              environment.sessionToken,
              'Basic ' + btoa(user.userName + ':' + user.password)
            );

            this.showMessage = false;
            sessionStorage.setItem('PRINCIPAL', JSON.stringify(answer));
            this.routeTo('/home');
          } else {
            sessionStorage.setItem('session', '');
            this.showMessage = true;
          }
        },
        error: (er) => {

          sessionStorage.setItem('session', '');
          this.showMessage = true;
          console.log(er);
        }
      });
    }
  }

  setDemoData(name: string, password: string) {
    let demoData = {
      message: 'authenticated',
      status: 'OK',
      user: { name: 'admin', roles: [{ authority: 'ROLE_ADMIN' }] },
    };

    sessionStorage.setItem('PRINCIPAL', JSON.stringify(demoData));

    sessionStorage.setItem(
      environment.sessionToken,
      'Basic ' + btoa(name + ':' + password)
    );

    this.routeTo('/home');
  }

  routeTo(path: string) {
    this.router.navigateByUrl(path);
  }
}
