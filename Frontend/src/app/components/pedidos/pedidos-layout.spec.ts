import { CommonModule } from '@angular/common';
import { NO_ERRORS_SCHEMA } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { of } from 'rxjs';

import { AuthService } from '../../services/auth.service';
import { PedidoService } from '../../services/pedido.service';
import { SaldoService } from '../../services/saldo.service';
import { DateRangePickerComponent } from '../shared/date-range-picker/date-range-picker.component';
import { PedidosComponent } from './pedidos.component';

describe('Filtros de pedidos: integración visual', () => {
  let fixture: ComponentFixture<PedidosComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CommonModule, FormsModule],
      declarations: [PedidosComponent, DateRangePickerComponent],
      providers: [
        { provide: AuthService, useValue: { hasRole: () => false, esRepartidor: () => false } },
        { provide: PedidoService, useValue: { listar: () => of([]) } },
        { provide: SaldoService, useValue: {} }
      ],
      schemas: [NO_ERRORS_SCHEMA]
    }).compileComponents();
    fixture = TestBed.createComponent(PedidosComponent);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  afterEach(() => fixture.destroy());

  it('mantiene la misma altura real en etapa, ruta, fechas y actualizar', () => {
    const controls = Array.from(fixture.nativeElement.querySelectorAll(
      '.filtros select, .filtros .date-trigger, .filtros .filtro-boton'
    )) as HTMLElement[];

    expect(controls.length).toBe(5);
    controls.forEach(control => {
      expect(control.getBoundingClientRect().height).withContext(control.outerHTML).toBe(50);
    });

    const labels = Array.from(fixture.nativeElement.querySelectorAll(
      '.filtros .filtro > span, .filtros .filter-label'
    )) as HTMLElement[];
    expect(labels.length).toBe(4);
    labels.forEach(label => {
      expect(getComputedStyle(label).fontSize).toBe('13px');
      expect(getComputedStyle(label).marginBottom).toBe('6px');
    });
  });

  it('muestra el selector de fechas del sistema (DESDE/HASTA) y conserva la apertura del calendario', () => {
    const trigger: HTMLButtonElement = fixture.nativeElement.querySelector('.date-trigger');
    const rotulo: HTMLElement = trigger.querySelector('small');
    expect(getComputedStyle(rotulo).display).toBe('block');
    expect(rotulo.textContent.trim().toLowerCase()).toBe('desde');

    trigger.click();
    fixture.detectChanges();
    expect(trigger.getAttribute('aria-expanded')).toBe('true');
    expect(fixture.nativeElement.querySelector('[role="dialog"]')).not.toBeNull();
  });

  function abrirFormularioDeEntrega(conEmpaque: boolean): void {
    const componente = fixture.componentInstance;
    componente.detalle = {
      idProforma: 7, noProforma: '123P', estadoPedido: 'EN_RUTA', condicionPago: 'CREDITO', idSucursal: 1, entregas: [], etapas: [], conEmpaque,
      bultos: conEmpaque ? [{ numero: 1, total: 2, unidades: 6, contenido: ['6 × Papel china'] }, { numero: 2, total: 2, unidades: 2, contenido: ['2 × Lápiz'] }] : [],
      lineas: [{ idDetalle: 1, codigo: 'A-1', producto: 'PAPEL CHINA', cantidad: 6, cantidadEntregada: 0, pendiente: 6 },
        { idDetalle: 2, codigo: 'B-2', producto: 'LAPIZ', cantidad: 2, cantidadEntregada: 0, pendiente: 2 }]
    } as any;
    componente.registrandoEntrega = true;
    componente.cantidades = { 1: 6, 2: 2 };
    fixture.detectChanges();
  }

  it('al entregar un pedido empacado muestra el control de cajas, no edita los productos y no ofrece descontar a mano', () => {
    abrirFormularioDeEntrega(true);
    const raiz: HTMLElement = fixture.nativeElement;

    expect(raiz.textContent).toContain('Control de cajas');
    expect(raiz.textContent).toContain('Bulto 1 de 2');
    expect(raiz.textContent).toContain('6 × Papel china');
    expect(raiz.querySelectorAll('.cantidad-entrega').length).toBe(0);
    expect(raiz.textContent).not.toContain('El inventario ya se descontó a mano');
  });

  it('al entregar un pedido sin empaque conserva las cantidades editables y la opción de descontar a mano', () => {
    abrirFormularioDeEntrega(false);
    const raiz: HTMLElement = fixture.nativeElement;

    expect(raiz.textContent).not.toContain('Control de cajas');
    expect(raiz.querySelectorAll('.cantidad-entrega').length).toBe(2);
    expect(raiz.textContent).toContain('El inventario ya se descontó a mano');
  });
});
