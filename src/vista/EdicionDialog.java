package vista;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.function.BooleanSupplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

//dialogo modal generico reutilizado para editar las 6 entidades desde ActualizacionesPanel
public class EdicionDialog extends JDialog {

    private final JPanel formulario = new JPanel(new GridBagLayout());
    private final GridBagConstraints gbc = new GridBagConstraints();
    private int fila = 0;
    private boolean guardado = false; //indica a la tabla si debe recargarse al cerrar

    public EdicionDialog(Component padre, String titulo) {
        //busca la ventana padre para centrar y bloquear el dialogo sobre ella
        super(padre == null ? null : SwingUtilities.getWindowAncestor(padre), titulo, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        formulario.setBackground(FormularioPanel.COLOR_FONDO);
        formulario.setBorder(BorderFactory.createEmptyBorder(20, 25, 10, 25));
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 6, 6, 6);

        JLabel lblTitulo = new JLabel(titulo);
        lblTitulo.setFont(FormularioPanel.FUENTE_SUBTITULO);
        lblTitulo.setForeground(FormularioPanel.COLOR_PRIMARIO);
        gbc.gridx = 0;
        gbc.gridy = fila++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(0, 6, 14, 6);
        formulario.add(lblTitulo, gbc);
        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 6, 6, 6);
    }

    //agrega una fila al dialogo: etiqueta fija en columna 0 y campo expandible en columna 1
    public void agregarFila(String etiqueta, JComponent campo) {
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(FormularioPanel.FUENTE_CAMPO);
        lbl.setForeground(FormularioPanel.COLOR_ETIQUETA);

        campo.setFont(FormularioPanel.FUENTE_CAMPO);
        campo.setPreferredSize(new Dimension(300, 34));

        gbc.gridx = 0;
        gbc.gridy = fila;
        gbc.weightx = 0;
        formulario.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        formulario.add(campo, gbc);
        fila++;
    }

    //recibe la lambda de validacion/guardado; solo cierra y regresa true si guardo bien
    public boolean mostrar(BooleanSupplier alGuardar) {
        JButton btnCancelar = crearBoton("Cancelar", FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO);
        JButton btnGuardar = crearBoton("Guardar cambios", FormularioPanel.COLOR_ACENTO, FormularioPanel.COLOR_FONDO);

        btnCancelar.addActionListener(e -> dispose());
        btnGuardar.addActionListener(e -> {
            //si la validacion o SQL falla devuelve false y mantiene el dialogo abierto
            if (alGuardar.getAsBoolean()) {
                guardado = true;
                dispose();
            }
        });

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        botones.setBackground(FormularioPanel.COLOR_FONDO);
        botones.setBorder(BorderFactory.createEmptyBorder(0, 15, 10, 15));
        botones.add(btnCancelar);
        botones.add(btnGuardar);

        getContentPane().setBackground(FormularioPanel.COLOR_FONDO);
        getContentPane().add(formulario, BorderLayout.CENTER);
        getContentPane().add(botones, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(btnGuardar);

        pack();
        setLocationRelativeTo(getOwner());
        setVisible(true);
        return guardado;
    }

    public void advertir(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Validación", JOptionPane.WARNING_MESSAGE);
    }

    public void informar(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Éxito", JOptionPane.INFORMATION_MESSAGE);
    }

    private JButton crearBoton(String texto, Color fondo, Color letra) {
        JButton btn = new JButton(texto);
        btn.setFont(FormularioPanel.FUENTE_BOTON);
        btn.setBackground(fondo);
        btn.setForeground(letra);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setPreferredSize(new Dimension(160, 36));
        return btn;
    }
}
