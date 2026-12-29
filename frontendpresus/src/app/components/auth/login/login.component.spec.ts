import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../../services/auth.service';
import { NotificationService } from '../../../services/notification.service';
import { LoginComponent } from './login.component';

describe('Mensajes de inicio de sesión', () => {
  const defecto = 'Datos inválidos. Verifica tu correo y contraseña.';

  it.each([
    [{ mensaje: 'Datos incompletos', error: 'Otro' }, 'Datos incompletos'],
    [{ error: 'Otra clave' }, defecto],
    [null, defecto],
    ['Texto', defecto],
    [{ mensaje: '' }, defecto],
  ] as const)('muestra el mensaje esperado ante 400 con %j', (body, esperado) => {
    const error = vi.fn();
    const auth = {
      isLoggedIn: () => false,
      login: () => throwError(() => ({ status: 400, error: body })),
    };
    TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        { provide: AuthService, useValue: auth },
        { provide: NotificationService, useValue: { error } },
        { provide: Router, useValue: { navigate: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    const component = fixture.componentInstance;
    component.loginForm.setValue({ email: 'test@example.org', password: 'test' });
    component.onSubmit();
    expect(error).toHaveBeenCalledWith(esperado, 'Error');
    expect(component.cargando).toBe(false);
  });
});
