import { Component, ViewEncapsulation, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { SolicitudService } from '../../../services/solicitud.service';
import { NotificationService } from '../../../services/notification.service';
import { AuthService } from '../../../services/auth.service';
import { Solicitud } from '../../../models/solicitud.model';

@Component({
    encapsulation: ViewEncapsulation.None,
    selector: 'app-registrar-solicitud',
    standalone: true,
    imports: [CommonModule, ReactiveFormsModule, RouterModule],
    templateUrl: './registrar-solicitud.component.html',
    styleUrls: ['./registrar-solicitud.component.css']
})
export class RegistrarSolicitudComponent implements OnInit {
    solicitudForm!: FormGroup;
    enviando = false;
    bloqueado = false;

    /** Debe coincidir con SolicitudServiceImpl.TITULO_TEMA_MIN / _MAX del backend */
    readonly TITULO_MIN = 10;
    readonly TITULO_MAX = 200;

    get tituloTema() {
        return this.solicitudForm.get('tituloTema');
    }

    /** Longitud real del título, ignorando espacios sobrantes (igual que el backend) */
    get tituloLargo(): number {
        const v: string = this.tituloTema?.value ?? '';
        return v.trim().replace(/\s+/g, ' ').length;
    }

    constructor(
        private fb: FormBuilder,
        private solicitudService: SolicitudService,
        private authService: AuthService,
        private router: Router,
        private notification: NotificationService
    ) {}

    ngOnInit(): void {
        this.solicitudForm = this.fb.group({
            tituloTema: ['', [
                Validators.required,
                Validators.minLength(this.TITULO_MIN),
                Validators.maxLength(this.TITULO_MAX)
            ]],
            modalidad: ['', Validators.required]
        });

        // Verificar si ya tiene solicitud activa
        this.solicitudService.listarMisSolicitudes().subscribe({
            next: (sols) => {
                const estadosPermiten = ['SUSPENDIDA', 'RECHAZADA'];
                const tieneActiva = sols.length > 0 && !sols.every((s: Solicitud) => estadosPermiten.includes(s.estado));
                if (tieneActiva) {
                    this.bloqueado = true;
                    this.notification.error(
                        'Ya tienes una solicitud de pre-sustentación registrada. No puedes crear otra.',
                        'Solicitud existente'
                    );
                }
            },
            error: () => {}
        });
    }

    enviarFormulario(): void {
        if (this.bloqueado) {
            this.notification.error('Ya tienes una solicitud registrada. No puedes crear otra.', 'No permitido');
            return;
        }
        if (this.solicitudForm.valid) {
            this.enviando = true;
            const estudianteId = this.authService.getUserId();

            // Normalizar igual que el backend antes de enviar
            const datos = {
                ...this.solicitudForm.value,
                tituloTema: (this.tituloTema?.value ?? '').trim().replace(/\s+/g, ' ')
            };

            this.solicitudService.registrarSolicitud(estudianteId, datos).subscribe({
                next: () => {
                    this.enviando = false;
                    this.notification.success('Tu tema de tesis ha sido registrado con éxito.', 'Registro Completado');
                    this.router.navigate(['/dashboard/solicitudes/mis-tramites']);
                },
                error: (err) => {
                    this.enviando = false;
                    const msg = err?.error?.error || err?.error?.mensaje || 'No se pudo guardar la solicitud.';
                    this.notification.error(msg, 'Error');
                }
            });
        } else {
            this.solicitudForm.markAllAsTouched();
            const t = this.tituloTema;
            if (t?.hasError('maxlength')) {
                this.notification.error(
                    `El título del tema no puede superar los ${this.TITULO_MAX} caracteres (llevas ${this.tituloLargo}).`,
                    'Tema demasiado extenso'
                );
            } else if (t?.hasError('minlength')) {
                this.notification.error(
                    `El título del tema debe tener al menos ${this.TITULO_MIN} caracteres.`,
                    'Tema demasiado corto'
                );
            } else {
                this.notification.error('Por favor, llena todos los campos correctamente.', 'Formulario Incompleto');
            }
        }
    }
}
