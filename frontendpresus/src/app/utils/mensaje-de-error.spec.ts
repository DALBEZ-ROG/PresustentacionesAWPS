// Expresiones originales utilizadas para caracterizar las dos variantes.
function mensajeDeError(err: { error?: any; status?: number }, porDefecto: string,
                        clave: 'error' | 'mensaje' = 'error') {
  if (clave === 'mensaje') return err.error?.mensaje || porDefecto;
  return err.error?.error || porDefecto;
}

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
