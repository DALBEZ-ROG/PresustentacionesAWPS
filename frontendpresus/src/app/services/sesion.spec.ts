import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { authInterceptor } from '../interceptors/auth.interceptor';
import { AuthService } from './auth.service';
import { EstadoService } from './estado.service';

describe('Sesión del frontend', () => {
  let http: HttpClient;
  let requests: HttpTestingController;
  const navigate = vi.fn();
  const claves = ['presus_token', 'user_id', 'user_role', 'user_name', 'email_noti_configurado'];

  beforeEach(() => {
    navigate.mockClear();
    const datos = new Map<string, string>();
    vi.stubGlobal('localStorage', {
      get length() { return datos.size; },
      getItem: (clave: string) => datos.get(clave) ?? null,
      setItem: (clave: string, valor: string) => datos.set(clave, String(valor)),
      removeItem: (clave: string) => datos.delete(clave),
    });
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(withInterceptors([authInterceptor])),
      provideHttpClientTesting(),
      { provide: Router, useValue: { navigate } },
    ] });
    http = TestBed.inject(HttpClient);
    requests = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    requests.verify();
  });

  it('envía Bearer únicamente con token', () => {
    for (const valor of [null, 'ejemplo']) {
      if (valor) localStorage.setItem('presus_token', valor);
      http.get('/api/datos').subscribe();
      const req = requests.expectOne('/api/datos');
      expect(req.request.headers.get('Authorization')).toBe(valor ? 'Bearer ejemplo' : null);
      req.flush({});
    }
  });

  it.each(['/api/datos', '/api/auth/login', '/api/auth/register'])('gestiona el 401 en %s', url => {
    claves.forEach(k => localStorage.setItem(k, '1'));
    const error = vi.fn();
    http.get(url).subscribe({ error });
    requests.expectOne(url).flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(error).toHaveBeenCalledWith(expect.objectContaining({ status: 401 }));
    if (url === '/api/datos') {
      expect(localStorage.length).toBe(1);
      expect(localStorage.getItem('email_noti_configurado')).toBe('1');
      expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { sesion: 'caducada' } });
    } else {
      claves.forEach(k => expect(localStorage.getItem(k)).toBe('1'));
      expect(navigate).not.toHaveBeenCalled();
    }
  });

  it('guarda y consulta la sesión y al salir conserva las preferencias', () => {
    const auth = TestBed.inject(AuthService);
    localStorage.setItem('dark_mode', 'true');
    auth.login({ email: '', password: '' }).subscribe();
    requests.expectOne(r => r.url.endsWith('/auth/login')).flush({
      token: 'ejemplo', id: 4, rol: 'ADMIN', nombre: 'Prueba', emailNotificaciones: null
    });
    expect(claves.map(k => localStorage.getItem(k))).toEqual(['ejemplo','4','ADMIN','Prueba','false']);
    expect([auth.getToken(), auth.getUserId(), auth.getRole(), auth.getUserName(),
      auth.hasEmailNotiConfigurado()]).toEqual(['ejemplo',4,'ADMIN','Prueba',false]);
    auth.marcarEmailNotiConfigurado();
    expect(auth.hasEmailNotiConfigurado()).toBe(true);
    auth.logout();
    claves.forEach(k => expect(localStorage.getItem(k)).toBeNull());
    expect(localStorage.getItem('dark_mode')).toBe('true');
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('omite las consultas periódicas sin token', () => {
    vi.useFakeTimers();
    const sub = TestBed.inject(EstadoService).pollingEstado(1, 100).subscribe();
    vi.advanceTimersByTime(300);
    requests.expectNone(() => true);
    sub.unsubscribe();
  });
});
