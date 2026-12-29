import { mensajeDeError } from './mensaje-de-error';

describe('Extracción de mensajes', () => {
  it('lee exclusivamente la clave indicada', () => {
    const err = { error: { error: 'A', mensaje: 'B' } };
    expect(mensajeDeError(err, 'D')).toBe('A');
    expect(mensajeDeError(err, 'D', 'mensaje')).toBe('B');
    expect(mensajeDeError({ error: { mensaje: 'B' } }, 'D')).toBe('D');
  });

  it.each([{}, { status: 0, error: null }, { error: 'texto' }, { error: { error: '' } }])(
    'conserva el texto alternativo con %j', err => {
      expect(mensajeDeError(err, 'Error de conexión.')).toBe('Error de conexión.');
    }
  );
});
