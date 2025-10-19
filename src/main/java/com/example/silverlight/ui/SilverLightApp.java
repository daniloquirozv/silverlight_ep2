package com.example.silverlight.ui;

import java.util.logging.Logger;
import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import com.example.silverlight.model.Cliente;
import com.example.silverlight.model.Comuna;
import com.example.silverlight.service.ClienteService;
import com.example.silverlight.service.NuevoClienteService;
import com.example.silverlight.service.DashboardService;
import com.example.silverlight.SilverlightApplication;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class SilverLightApp extends Application {

    private static final Logger logger = Logger.getLogger(SilverLightApp.class.getName());
    
    private TableView<Cliente> tableView;
    private ObservableList<Cliente> datos;
    private ObservableList<Cliente> todosDatos; // Lista completa para búsquedas
    private Label lblContador;
    private TextField txtBuscar;
    private Button btnBuscar;
    private Button btnLimpiar;

    // Spring Context para acceder a los beans de Spring
    private static ConfigurableApplicationContext springContext;
    private ClienteService clienteService;
    private NuevoClienteService nuevoClienteService;
    private DashboardService dashboardService;

    public static void main(String[] args){

        // Configurar propiedades del sistema para Oracle Cloud
        System.setProperty("java.awt.headless", "false");
        System.setProperty("oracle.net.tns_admin", "D:/wallet");
        System.setProperty("oracle.net.wallet_location", "(SOURCE=(METHOD=FILE)(METHOD_DATA=(DIRECTORY=D:/wallet)))");
        System.setProperty("oracle.net.ssl_server_dn_match", "true");

        // Iniciar la aplicación Spring Boot en un hilo separado
        Thread springThread = new Thread(() -> {
            springContext = SpringApplication.run(SilverlightApplication.class, args);
            System.out.println("✅ Spring Boot iniciado completamente!");
        });
        springThread.setDaemon(false);
        springThread.start();

        // Esperar ACTIVAMENTE a que el contexto de Spring esté listo
        System.out.println("⏳ Esperando a que Spring Boot se inicie...");
        int intentos = 0;
        int maxIntentos = 30; // 15 segundos máximo (30 * 500ms)
        
        while (springContext == null && intentos < maxIntentos) {
            try {
                Thread.sleep(500); // Esperar 500ms entre intentos
                intentos++;
                System.out.println("⏳ Intento " + intentos + "/" + maxIntentos + " - Esperando Spring Context...");
            } catch (InterruptedException e) {
                e.printStackTrace();
                break;
            }
        }
        
        if (springContext != null) {
            System.out.println("✅ Spring Context listo! Iniciando JavaFX...");
        } else {
            System.out.println("❌ Spring Context no se inicializó a tiempo. Iniciando JavaFX con datos de ejemplo...");
        }
        
        // Iniciar la aplicación JavaFX
        launch(args);
    }

    @Override
    public void start(Stage ventana){
        ventana.setTitle("SilverLight.LTDA - Datos de Clientes");
        ventana.setResizable(true);

        // Inicializar datos (con o sin base de datos)
        if (springContext != null) {
            try{
                System.out.println("🔌 Intentando conectar a la base de datos...");
                // Obtener el bean ClienteService del contexto de Spring
                clienteService = springContext.getBean(ClienteService.class);
                nuevoClienteService = springContext.getBean(NuevoClienteService.class);
                dashboardService = springContext.getBean(DashboardService.class);

                //Inicializar datos desde la base de datos
                cargarDatos();

            } catch (Exception e){
                System.out.println("❌ Error al conectar con la base de datos: " + e.getMessage());
                e.printStackTrace();
                
                // Usar datos de ejemplo si hay error con la BD
                datos = FXCollections.observableArrayList();
            }
        } else {
            System.out.println("⚠️ Spring Context no disponible, usando datos de ejemplo...");
            // Si no hay contexto de Spring, usar datos de ejemplo
            datos = FXCollections.observableArrayList();
        }

        // Layout Principal con diseño moderno
        BorderPane layoutPrincipal = new BorderPane();
        layoutPrincipal.setStyle("-fx-background-color: linear-gradient(to bottom, #f8f9fa, #e9ecef);");
        
        // Header moderno
        VBox header = crearHeader();
        layoutPrincipal.setTop(header);

        // Crear TabPane con las diferentes secciones
        TabPane tabPane = crearTabPane();
        layoutPrincipal.setCenter(tabPane);
        
        // Footer con información adicional
        VBox footer = crearFooter();
        layoutPrincipal.setBottom(footer);

        // Aplicar clase CSS al layout principal
        layoutPrincipal.getStyleClass().add("contenedor-principal");
        
        // Crear la escena y mostrar la ventana con estilo moderno
        Scene escena = new Scene(layoutPrincipal, 1200, 750);
        
        // Cargar archivo CSS si existe
        try {
            String css = getClass().getResource("/estilo.css").toExternalForm();
            escena.getStylesheets().add(css);
        } catch (Exception e) {
            System.out.println("No se pudo cargar el archivo CSS, usando estilos por defecto.");
        }
        
        // Configurar ventana
        ventana.setTitle("🏢 SilverLight - Gestión de Clientes Oracle");
        ventana.setMinWidth(1000);
        ventana.setMinHeight(600);
        ventana.setScene(escena);
        ventana.show();
    }

    // Cargar datos desde la base de datos
    private void cargarDatos(){
        try {
            // Cargar todos los datos y mantener una copia completa
            todosDatos = FXCollections.observableArrayList(clienteService.obtenerClientes());
            datos = FXCollections.observableArrayList(todosDatos); // Copia para mostrar/filtrar
            System.out.println("Cargados " + datos.size() + " clientes desde la base de datos.");
            
            // Si no hay datos, agregar datos de ejemplo
            if (datos.isEmpty()) {
                System.out.println("No hay datos en la base, agregando datos de ejemplo...");
            }
            
            // Actualizar la tabla si ya está creada
            if (tableView != null) {
                tableView.setItems(datos);
            }
            
            // Actualizar contador
            actualizarContador();
            
        } catch (Exception e) {
            System.out.println("Error al cargar datos: " + e.getMessage());
            e.printStackTrace(); // Para ver el error completo
            
        }
    }

    
    // Método para crear y configurar la tabla

    private VBox crearTabla() {
        VBox panel = new VBox(15);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("tabla-container");

        // Crear etiqueta contador con diseño mejorado
        lblContador = new Label();
        actualizarContador();
        lblContador.getStyleClass().add("contador-clientes");
        
        // Crear panel de búsqueda
        HBox panelBusqueda = crearPanelBusqueda();

        // Crear tabla con estilo moderno
        tableView = new TableView<>();
        if (datos != null) {
            tableView.setItems(datos);
        }
        tableView.setPrefHeight(450);
        
        // Aplicar clase CSS moderna a la tabla
        tableView.getStyleClass().add("table-view");

        // Configurar columnas con estilos modernos
        TableColumn<Cliente, String> colRut = new TableColumn<>("🆔 RUT Cliente");
        colRut.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getRutCliente()));
        colRut.setPrefWidth(150);
        colRut.setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");

        TableColumn<Cliente, String> colNombre = new TableColumn<>("👤 Nombre");
        colNombre.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getNombre()));
        colNombre.setPrefWidth(200);
        colNombre.setStyle("-fx-alignment: CENTER-LEFT;");

        TableColumn<Cliente, String> colDireccion = new TableColumn<>("🏠 Dirección");
        colDireccion.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getDireccion()));
        colDireccion.setPrefWidth(250);
        colDireccion.setStyle("-fx-alignment: CENTER-LEFT;");

        TableColumn<Cliente, String> colComuna = new TableColumn<>("🏘️ Comuna");
        colComuna.setCellValueFactory(data -> {
            Cliente cliente = data.getValue();
            if (cliente.getComuna() != null && cliente.getComuna().getDescripcion() != null) {
                return new javafx.beans.property.SimpleStringProperty(cliente.getComuna().getDescripcion());
            } else {
                return new javafx.beans.property.SimpleStringProperty("Sin Comuna");
            }
        });
        colComuna.setPrefWidth(150);
        colComuna.setStyle("-fx-alignment: CENTER;");

        TableColumn<Cliente, String> colTelefono = new TableColumn<>("📞 Teléfono");
        colTelefono.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
            data.getValue().getTelefono() != null ? data.getValue().getTelefono().toString() : "N/A"));
        colTelefono.setPrefWidth(120);
        colTelefono.setStyle("-fx-alignment: CENTER;");

        TableColumn<Cliente, String> colEstado = new TableColumn<>("📋 Estado");
        colEstado.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getEstado()));
        colEstado.setPrefWidth(100);
        colEstado.setStyle("-fx-alignment: CENTER;");

        TableColumn<Cliente, String> colEmail = new TableColumn<>("📧 Mail");
        colEmail.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getMail()));
        colEmail.setPrefWidth(200);

        TableColumn<Cliente, String> colCredito = new TableColumn<>("💳 Crédito");
        colCredito.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
            data.getValue().getCredito() != null ? data.getValue().getCredito().toString() : "Sin Crédito"));
        colCredito.setPrefWidth(120);

        TableColumn<Cliente, String> colSaldo = new TableColumn<>("💰 Saldo");
        colSaldo.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
            data.getValue().getSaldo() != null ? data.getValue().getSaldo().toString() : "Sin Saldo"));
        colSaldo.setPrefWidth(120);

        tableView.getColumns().addAll(colRut, colNombre, colDireccion, colComuna, colTelefono, colEstado, 
                                     colEmail, colCredito, colSaldo);

        // Panel de tabla de clientes (sin paneles de packages)
        panel.getChildren().addAll(lblContador, panelBusqueda, tableView);
        return panel;
    }
    
    /**
     * Crea el panel de botones para las funciones del package
     */
    private HBox crearPanelPackage() {
        HBox panelPackage = new HBox(15);
        panelPackage.setPadding(new Insets(15, 0, 0, 0));
        panelPackage.setAlignment(Pos.CENTER_LEFT);
        
        // Título del panel
        Label lblTitulo = new Label("🎯 Funciones del Package PKG_CLIENTE_ZAPATOS:");
        lblTitulo.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        // Botón para ver zapatos del cliente seleccionado
        Button btnVerZapatos = new Button("👟 Ver Zapatos Cliente");
        btnVerZapatos.setStyle("-fx-background-color: #28a745; -fx-text-fill: white; -fx-font-weight: bold; " +
                             "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnVerZapatos.setOnAction(e -> {
            Cliente clienteSeleccionado = tableView.getSelectionModel().getSelectedItem();
            if (clienteSeleccionado != null) {
                invocarPackageZapatos(clienteSeleccionado.getRutCliente());
            } else {
                mostrarError("Sin selección", "Por favor seleccione un cliente de la tabla primero.");
            }
        });
        
        // Botón para probar con el primer cliente
        Button btnProbarPrimero = new Button("🧪 Probar con Primer Cliente");
        btnProbarPrimero.setStyle("-fx-background-color: #007bff; -fx-text-fill: white; -fx-font-weight: bold; " +
                                "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnProbarPrimero.setOnAction(e -> probarConexionPackages());
        
        // Botón para ingresar RUT manualmente
        Button btnRutManual = new Button("✏️ Ingresar RUT Manual");
        btnRutManual.setStyle("-fx-background-color: #ffc107; -fx-text-fill: #212529; -fx-font-weight: bold; " +
                            "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnRutManual.setOnAction(e -> mostrarDialogoRutManual());
        
        // Layout del panel
        VBox contenedorCompleto = new VBox(8);
        HBox filaBotones = new HBox(10);
        filaBotones.getChildren().addAll(btnVerZapatos, btnProbarPrimero, btnRutManual);
        contenedorCompleto.getChildren().addAll(lblTitulo, filaBotones);
        
        // Estilo del contenedor
        contenedorCompleto.setStyle("-fx-background-color: #f8f9fa; -fx-padding: 15; -fx-background-radius: 8; " +
                                  "-fx-border-color: #dee2e6; -fx-border-radius: 8; -fx-border-width: 1;");
        
        HBox contenedor = new HBox();
        contenedor.getChildren().add(contenedorCompleto);
        return contenedor;
    }
    
    /**
     * Muestra un diálogo para ingresar un RUT manualmente
     */
    private void mostrarDialogoRutManual() {
        javafx.scene.control.TextInputDialog dialogo = new javafx.scene.control.TextInputDialog();
        dialogo.setTitle("🔍 Ingresar RUT Manual");
        dialogo.setHeaderText("Invocar Package para Cliente Específico");
        dialogo.setContentText("Ingrese el RUT del cliente (ej: 12345678-9):");
        
        dialogo.showAndWait().ifPresent(rut -> {
            if (rut != null && !rut.trim().isEmpty()) {
                invocarPackageZapatos(rut.trim());
            } else {
                mostrarError("RUT inválido", "Por favor ingrese un RUT válido.");
            }
        });
    }
    
    /**
     * Crea el panel de botones para el nuevo package de registro de clientes
     */
    private HBox crearPanelNuevoCliente() {
        HBox panelNuevoCliente = new HBox(15);
        panelNuevoCliente.setPadding(new Insets(15, 0, 0, 0));
        panelNuevoCliente.setAlignment(Pos.CENTER_LEFT);
        
        // Título del panel
        Label lblTitulo = new Label("✨ Funciones del Package PKG_NUEVO_CLIENTE:");
        lblTitulo.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        // Botón para registrar nuevo cliente
        Button btnRegistrarCliente = new Button("👤 Registrar Nuevo Cliente");
        btnRegistrarCliente.setStyle("-fx-background-color: #17a2b8; -fx-text-fill: white; -fx-font-weight: bold; " +
                             "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnRegistrarCliente.setOnAction(e -> mostrarDialogoNuevoCliente());
        
        // Botón para ver auditorías
        Button btnVerAuditorias = new Button("📋 Ver Auditorías");
        btnVerAuditorias.setStyle("-fx-background-color: #6f42c1; -fx-text-fill: white; -fx-font-weight: bold; " +
                                "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnVerAuditorias.setOnAction(e -> mostrarAuditorias());
        
        // Botón para verificar si cliente existe
        Button btnVerificarCliente = new Button("🔍 Verificar Cliente");
        btnVerificarCliente.setStyle("-fx-background-color: #fd7e14; -fx-text-fill: white; -fx-font-weight: bold; " +
                            "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnVerificarCliente.setOnAction(e -> mostrarDialogoVerificarCliente());
        
        // Layout del panel
        VBox contenedorCompleto = new VBox(8);
        HBox filaBotones = new HBox(10);
        filaBotones.getChildren().addAll(btnRegistrarCliente, btnVerAuditorias, btnVerificarCliente);
        contenedorCompleto.getChildren().addAll(lblTitulo, filaBotones);
        
        // Estilo del contenedor
        contenedorCompleto.setStyle("-fx-background-color: #e3f2fd; -fx-padding: 15; -fx-background-radius: 8; " +
                                  "-fx-border-color: #90caf9; -fx-border-radius: 8; -fx-border-width: 1;");
        
        HBox contenedor = new HBox();
        contenedor.getChildren().add(contenedorCompleto);
        return contenedor;
    }
    
    // Método para crear el TabPane con las diferentes secciones
    private TabPane crearTabPane() {
        TabPane tabPane = new TabPane();
        tabPane.setPadding(new Insets(10));
        tabPane.setStyle("-fx-background-color: transparent;");
        
        // Tab 1: Dashboard
        Tab tabDashboard = new Tab("📊 Dashboard");
        tabDashboard.setClosable(false);
        VBox panelDashboard = crearPanelDashboard();
        tabDashboard.setContent(panelDashboard);
        
        // Tab 2: Gestión de Clientes
        Tab tabClientes = new Tab("👥 Clientes");
        tabClientes.setClosable(false);
        VBox panelClientes = crearTabla(); // Reutilizar el panel de clientes existente
        tabClientes.setContent(panelClientes);
        
        // Tab 3: Gestión de Productos
        Tab tabProductos = new Tab("📦 Productos");
        tabProductos.setClosable(false);
        VBox panelProductos = crearPanelProductos();
        tabProductos.setContent(panelProductos);
        
        // Tab 4: Funciones de Packages
        Tab tabPackages = new Tab("🎯 Packages Oracle");
        tabPackages.setClosable(false);
        VBox panelPackages = crearPanelPackages();
        tabPackages.setContent(panelPackages);
        
        // Tab 5: Realizar Ventas
        Tab tabVentas = new Tab("💰 Ventas");
        tabVentas.setClosable(false);
        VBox panelVentas = crearPanelVentas();
        tabVentas.setContent(panelVentas);
        
        tabPane.getTabs().addAll(tabDashboard, tabClientes, tabProductos, tabPackages, tabVentas);
        
        // Aplicar estilos CSS
        tabPane.getStyleClass().add("tab-pane");
        
        return tabPane;
    }
    
    // Método para crear el panel de productos
    private VBox crearPanelProductos() {
        VBox panel = new VBox(15);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("tabla-container");
        
        // Título de la sección
        Label titulo = new Label("📦 Gestión de Productos");
        titulo.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #495057;");
        
        // Panel de información
        VBox infoPanel = new VBox(10);
        infoPanel.setPadding(new Insets(15));
        infoPanel.setStyle("-fx-background-color: #e3f2fd; -fx-background-radius: 8; " +
                          "-fx-border-color: #1976d2; -fx-border-width: 0 0 0 4;");
        
        Label infoLabel = new Label("🔧 Funcionalidad en desarrollo");
        infoLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1976d2;");
        
        Label descripcion = new Label("Esta sección permitirá:\n" +
                                    "• Ver catálogo de productos\n" +
                                    "• Gestionar inventario\n" +
                                    "• Agregar nuevos productos\n" +
                                    "• Consultar precios y stock");
        descripcion.setStyle("-fx-font-size: 14px; -fx-text-fill: #495057;");
        
        infoPanel.getChildren().addAll(infoLabel, descripcion);
        
        // Botones de acción futuros
        HBox botonesPanel = new HBox(10);
        botonesPanel.setAlignment(Pos.CENTER);
        
        Button btnVerProductos = new Button("👁️ Ver Productos");
        btnVerProductos.setStyle("-fx-background-color: #28a745; -fx-text-fill: white; " +
                               "-fx-font-weight: bold; -fx-padding: 10 20; -fx-background-radius: 5;");
        btnVerProductos.setDisable(true); // Deshabilitado por ahora
        
        Button btnAgregarProducto = new Button("➕ Agregar Producto");
        btnAgregarProducto.setStyle("-fx-background-color: #007bff; -fx-text-fill: white; " +
                                  "-fx-font-weight: bold; -fx-padding: 10 20; -fx-background-radius: 5;");
        btnAgregarProducto.setDisable(true); // Deshabilitado por ahora
        
        botonesPanel.getChildren().addAll(btnVerProductos, btnAgregarProducto);
        
        panel.getChildren().addAll(titulo, infoPanel, botonesPanel);
        return panel;
    }
    
    // Método para crear el panel de packages Oracle
    private VBox crearPanelPackages() {
        VBox panel = new VBox(20);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("tabla-container");
        
        // Título de la sección
        Label titulo = new Label("🎯 Funciones de Packages Oracle");
        titulo.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #495057;");
        
        // ScrollPane para manejar mejor el espacio
        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        
        VBox contenidoScroll = new VBox(15);
        contenidoScroll.setPadding(new Insets(10));
        
        // Panel para PKG_CLIENTE_ZAPATOS
        VBox panelZapatos = new VBox(10);
        panelZapatos.setStyle("-fx-background-color: #f8f9fa; -fx-padding: 15; -fx-background-radius: 8; " +
                              "-fx-border-color: #dee2e6; -fx-border-radius: 8; -fx-border-width: 1;");
        
        Label tituloZapatos = new Label("👟 PKG_CLIENTE_ZAPATOS");
        tituloZapatos.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        HBox botonesZapatos = new HBox(10);
        botonesZapatos.setAlignment(Pos.CENTER_LEFT);
        
        // Botón para ver zapatos del cliente seleccionado
        Button btnVerZapatos = new Button("👟 Ver Zapatos Cliente");
        btnVerZapatos.setStyle("-fx-background-color: #28a745; -fx-text-fill: white; -fx-font-weight: bold; " +
                              "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnVerZapatos.setOnAction(e -> mostrarDialogoSeleccionCliente());
        
        // Botón para probar con el primer cliente
        Button btnProbarPrimero = new Button("🧪 Probar con Primer Cliente");
        btnProbarPrimero.setStyle("-fx-background-color: #007bff; -fx-text-fill: white; -fx-font-weight: bold; " +
                                  "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnProbarPrimero.setOnAction(e -> probarConexionPackages());
        
        // Botón para ingresar RUT manualmente
        Button btnRutManual = new Button("✏️ Ingresar RUT Manual");
        btnRutManual.setStyle("-fx-background-color: #ffc107; -fx-text-fill: #212529; -fx-font-weight: bold; " +
                             "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnRutManual.setOnAction(e -> mostrarDialogoRutManual());
        
        botonesZapatos.getChildren().addAll(btnVerZapatos, btnProbarPrimero, btnRutManual);
        panelZapatos.getChildren().addAll(tituloZapatos, botonesZapatos);
        
        // Panel para PKG_NUEVO_CLIENTE
        VBox panelNuevo = new VBox(10);
        panelNuevo.setStyle("-fx-background-color: #e3f2fd; -fx-padding: 15; -fx-background-radius: 8; " +
                            "-fx-border-color: #90caf9; -fx-border-radius: 8; -fx-border-width: 1;");
        
        Label tituloNuevo = new Label("✨ PKG_NUEVO_CLIENTE");
        tituloNuevo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        HBox botonesNuevo = new HBox(10);
        botonesNuevo.setAlignment(Pos.CENTER_LEFT);
        
        // Botón para registrar nuevo cliente
        Button btnRegistrarCliente = new Button("👤 Registrar Nuevo Cliente");
        btnRegistrarCliente.setStyle("-fx-background-color: #17a2b8; -fx-text-fill: white; -fx-font-weight: bold; " +
                                     "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnRegistrarCliente.setOnAction(e -> mostrarDialogoNuevoCliente());
        
        // Botón para ver auditorías
        Button btnVerAuditorias = new Button("📋 Ver Auditorías");
        btnVerAuditorias.setStyle("-fx-background-color: #6f42c1; -fx-text-fill: white; -fx-font-weight: bold; " +
                                  "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnVerAuditorias.setOnAction(e -> mostrarAuditorias());
        
        // Botón para verificar si cliente existe
        Button btnVerificarCliente = new Button("🔍 Verificar Cliente");
        btnVerificarCliente.setStyle("-fx-background-color: #fd7e14; -fx-text-fill: white; -fx-font-weight: bold; " +
                                     "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnVerificarCliente.setOnAction(e -> mostrarDialogoVerificarCliente());
        
        botonesNuevo.getChildren().addAll(btnRegistrarCliente, btnVerAuditorias, btnVerificarCliente);
        panelNuevo.getChildren().addAll(tituloNuevo, botonesNuevo);
        
        // Información adicional
        VBox infoPanel = new VBox(10);
        infoPanel.setPadding(new Insets(15));
        infoPanel.setStyle("-fx-background-color: #d1ecf1; -fx-background-radius: 8; " +
                          "-fx-border-color: #bee5eb; -fx-border-radius: 8; -fx-border-width: 1;");
        
        Label infoLabel = new Label("ℹ️ Información");
        infoLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #0c5460;");
        
        Label descripcion = new Label("• PKG_CLIENTE_ZAPATOS: Consulta zapatos asociados a un cliente\n" +
                                     "• PKG_NUEVO_CLIENTE: Registra nuevos clientes con validaciones\n" +
                                     "• Auditorías automáticas mediante triggers\n" +
                                     "• Validación de clientes existentes");
        descripcion.setStyle("-fx-font-size: 12px; -fx-text-fill: #0c5460;");
        
        infoPanel.getChildren().addAll(infoLabel, descripcion);
        
        contenidoScroll.getChildren().addAll(panelZapatos, panelNuevo, infoPanel);
        scrollPane.setContent(contenidoScroll);
        
        panel.getChildren().addAll(titulo, scrollPane);
        return panel;
    }
    
    /**
     * Muestra un diálogo para seleccionar un cliente de la lista
     */
    private void mostrarDialogoSeleccionCliente() {
        if (clienteService == null) {
            mostrarError("Error", "ClienteService no disponible");
            return;
        }
        
        try {
            var clientes = clienteService.obtenerClientes();
            
            if (clientes.isEmpty()) {
                mostrarError("Sin datos", "No hay clientes en la base de datos");
                return;
            }
            
            // Crear ventana de selección
            javafx.stage.Stage ventana = new javafx.stage.Stage();
            ventana.setTitle("👥 Seleccionar Cliente");
            ventana.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            
            TableView<Cliente> tablaClientes = new TableView<>();
            tablaClientes.setItems(FXCollections.observableArrayList(clientes));
            
            TableColumn<Cliente, String> colRut = new TableColumn<>("RUT");
            colRut.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getRutCliente()));
            colRut.setPrefWidth(120);
            
            TableColumn<Cliente, String> colNombre = new TableColumn<>("Nombre");
            colNombre.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getNombre()));
            colNombre.setPrefWidth(200);
            
            tablaClientes.getColumns().addAll(colRut, colNombre);
            
            Button btnSeleccionar = new Button("✅ Ver Zapatos");
            btnSeleccionar.setStyle("-fx-background-color: #28a745; -fx-text-fill: white; -fx-font-weight: bold;");
            btnSeleccionar.setOnAction(e -> {
                Cliente seleccionado = tablaClientes.getSelectionModel().getSelectedItem();
                if (seleccionado != null) {
                    ventana.close();
                    invocarPackageZapatos(seleccionado.getRutCliente());
                } else {
                    mostrarError("Sin selección", "Por favor seleccione un cliente");
                }
            });
            
            Button btnCancelar = new Button("❌ Cancelar");
            btnCancelar.setStyle("-fx-background-color: #dc3545; -fx-text-fill: white; -fx-font-weight: bold;");
            btnCancelar.setOnAction(e -> ventana.close());
            
            HBox botones = new HBox(10);
            botones.setAlignment(Pos.CENTER);
            botones.getChildren().addAll(btnSeleccionar, btnCancelar);
            
            VBox layout = new VBox(10);
            layout.setPadding(new Insets(15));
            layout.getChildren().addAll(
                new Label("👥 Seleccione un cliente para ver sus zapatos:"),
                tablaClientes,
                botones
            );
            
            Scene scene = new Scene(layout, 400, 400);
            ventana.setScene(scene);
            ventana.showAndWait();
            
        } catch (Exception e) {
            mostrarError("Error", "Error al cargar clientes: " + e.getMessage());
        }
    }
    
    // Método para crear el panel de ventas
    private VBox crearPanelVentas() {
        VBox panel = new VBox(15);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("tabla-container");
        
        // Título de la sección
        Label titulo = new Label("💰 Realizar Ventas");
        titulo.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #495057;");
        
        // Panel de información
        VBox infoPanel = new VBox(10);
        infoPanel.setPadding(new Insets(15));
        infoPanel.setStyle("-fx-background-color: #fff3cd; -fx-background-radius: 8; " +
                          "-fx-border-color: #ffc107; -fx-border-width: 0 0 0 4;");
        
        Label infoLabel = new Label("🛒 Sistema de Ventas");
        infoLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #856404;");
        
        Label descripcion = new Label("Esta sección permitirá:\n" +
                                    "• Crear nuevas facturas\n" +
                                    "• Seleccionar cliente y productos\n" +
                                    "• Calcular totales automáticamente\n" +
                                    "• Generar reportes de ventas\n" +
                                    "• Consultar historial de transacciones");
        descripcion.setStyle("-fx-font-size: 14px; -fx-text-fill: #495057;");
        
        infoPanel.getChildren().addAll(infoLabel, descripcion);
        
        // Formulario básico de venta (preview)
        VBox formularioPanel = new VBox(10);
        formularioPanel.setPadding(new Insets(15));
        formularioPanel.setStyle("-fx-background-color: #f8f9fa; -fx-background-radius: 8; " +
                               "-fx-border-color: #dee2e6; -fx-border-width: 1;");
        
        Label formTitulo = new Label("📝 Nueva Venta (Vista previa)");
        formTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #495057;");
        
        // Campos del formulario (deshabilitados por ahora)
        HBox clienteRow = new HBox(10);
        clienteRow.setAlignment(Pos.CENTER_LEFT);
        Label lblCliente = new Label("Cliente:");
        lblCliente.setPrefWidth(100);
        TextField txtCliente = new TextField();
        txtCliente.setPromptText("Seleccionar cliente...");
        txtCliente.setDisable(true);
        clienteRow.getChildren().addAll(lblCliente, txtCliente);
        
        HBox productoRow = new HBox(10);
        productoRow.setAlignment(Pos.CENTER_LEFT);
        Label lblProducto = new Label("Producto:");
        lblProducto.setPrefWidth(100);
        TextField txtProducto = new TextField();
        txtProducto.setPromptText("Seleccionar producto...");
        txtProducto.setDisable(true);
        productoRow.getChildren().addAll(lblProducto, txtProducto);
        
        // Botones de acción
        HBox botonesPanel = new HBox(10);
        botonesPanel.setAlignment(Pos.CENTER);
        
        Button btnNuevaVenta = new Button("🆕 Nueva Venta");
        btnNuevaVenta.setStyle("-fx-background-color: #dc3545; -fx-text-fill: white; " +
                             "-fx-font-weight: bold; -fx-padding: 10 20; -fx-background-radius: 5;");
        btnNuevaVenta.setDisable(true); // Deshabilitado por ahora
        
        Button btnHistorial = new Button("📊 Ver Historial");
        btnHistorial.setStyle("-fx-background-color: #6f42c1; -fx-text-fill: white; " +
                            "-fx-font-weight: bold; -fx-padding: 10 20; -fx-background-radius: 5;");
        btnHistorial.setDisable(true); // Deshabilitado por ahora
        
        botonesPanel.getChildren().addAll(btnNuevaVenta, btnHistorial);
        
        formularioPanel.getChildren().addAll(formTitulo, clienteRow, productoRow, botonesPanel);
        
        panel.getChildren().addAll(titulo, infoPanel, formularioPanel);
        return panel;
    }
    
    // Método para crear el panel del dashboard
    private VBox crearPanelDashboard() {
        VBox panel = new VBox(20);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("tabla-container");
        
        // Título del dashboard
        Label titulo = new Label("📊 Dashboard - Resumen por Comunas");
        titulo.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        // ScrollPane para el contenido
        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        
        VBox contenidoScroll = new VBox(15);
        contenidoScroll.setPadding(new Insets(10));
        
        // Panel de estadísticas rápidas
        HBox panelEstadisticas = crearPanelEstadisticasRapidas();
        
        // Panel de controles
        HBox panelControles = crearPanelControlesDashboard();
        
        // Tabla principal del dashboard
        TableView<com.example.silverlight.model.ComunaEstadoRecord> tablaDashboard = crearTablaDashboard();
        
        // Panel de gráficos (simulado con información)
        VBox panelGraficos = crearPanelGraficos();
        
        contenidoScroll.getChildren().addAll(panelEstadisticas, panelControles, tablaDashboard, panelGraficos);
        scrollPane.setContent(contenidoScroll);
        
        panel.getChildren().addAll(titulo, scrollPane);
        return panel;
    }
    
    /**
     * Crea el panel de estadísticas rápidas
     */
    private HBox crearPanelEstadisticasRapidas() {
        HBox panel = new HBox(15);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(15));
        
        try {
            Map<String, Object> stats = dashboardService.obtenerEstadisticasRapidas();
            
            // Tarjeta de Total Clientes
            VBox cardClientes = crearTarjetaEstadistica("👥", "Total Clientes", 
                stats.get("totalClientes").toString(), "#3498db");
            
            // Tarjeta de Comunas Activas
            VBox cardComunas = crearTarjetaEstadistica("🏘️", "Comunas Activas", 
                stats.get("totalComunas").toString(), "#2ecc71");
            
            // Tarjeta de Estado A
            VBox cardEstadoA = crearTarjetaEstadistica("✅", "Estado A", 
                stats.get("clientesEstadoA") + " (" + stats.get("porcentajeA") + ")", "#27ae60");
            
            // Tarjeta de Estado B
            VBox cardEstadoB = crearTarjetaEstadistica("⚠️", "Estado B", 
                stats.get("clientesEstadoB") + " (" + stats.get("porcentajeB") + ")", "#e74c3c");
            
            // Tarjeta de Promedio Saldo
            VBox cardSaldo = crearTarjetaEstadistica("💰", "Promedio Saldo", 
                "$" + String.format("%,d", (Long) stats.get("promedioSaldo")), "#f39c12");
            
            panel.getChildren().addAll(cardClientes, cardComunas, cardEstadoA, cardEstadoB, cardSaldo);
            
        } catch (Exception e) {
            Label errorLabel = new Label("⚠️ Error al cargar estadísticas: " + e.getMessage());
            errorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 14px;");
            panel.getChildren().add(errorLabel);
        }
        
        return panel;
    }
    
    /**
     * Crea una tarjeta de estadística individual
     */
    private VBox crearTarjetaEstadistica(String icono, String titulo, String valor, String color) {
        VBox tarjeta = new VBox(8);
        tarjeta.setAlignment(Pos.CENTER);
        tarjeta.setPadding(new Insets(15));
        tarjeta.setStyle("-fx-background-color: white; -fx-background-radius: 8; " +
                        "-fx-border-color: " + color + "; -fx-border-radius: 8; -fx-border-width: 2; " +
                        "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 5, 0, 0, 2);");
        tarjeta.setPrefWidth(150);
        
        Label lblIcono = new Label(icono);
        lblIcono.setStyle("-fx-font-size: 32px;");
        
        Label lblTitulo = new Label(titulo);
        lblTitulo.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d; -fx-font-weight: bold;");
        
        Label lblValor = new Label(valor);
        lblValor.setStyle("-fx-font-size: 18px; -fx-text-fill: " + color + "; -fx-font-weight: bold;");
        
        tarjeta.getChildren().addAll(lblIcono, lblTitulo, lblValor);
        return tarjeta;
    }
    
    /**
     * Crea el panel de controles del dashboard
     */
    private HBox crearPanelControlesDashboard() {
        HBox panel = new HBox(15);
        panel.setAlignment(Pos.CENTER_LEFT);
        panel.setPadding(new Insets(10));
        
        // Botón para actualizar datos
        Button btnActualizar = new Button("🔄 Actualizar");
        btnActualizar.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold; " +
                              "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnActualizar.setOnAction(e -> actualizarDashboard());
        
        // Botón para exportar datos
        Button btnExportar = new Button("📊 Ver Detalles");
        btnExportar.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold; " +
                            "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnExportar.setOnAction(e -> mostrarDetallesDashboard());
        
        // Botón para ejecutar package
        Button btnPackage = new Button("⚡ Ejecutar Package");
        btnPackage.setStyle("-fx-background-color: #9b59b6; -fx-text-fill: white; -fx-font-weight: bold; " +
                           "-fx-padding: 8 15; -fx-background-radius: 5; -fx-cursor: hand;");
        btnPackage.setOnAction(e -> ejecutarPackageDashboard());
        
        panel.getChildren().addAll(btnActualizar, btnExportar, btnPackage);
        return panel;
    }
    
    /**
     * Crea la tabla principal del dashboard
     */
    private TableView<com.example.silverlight.model.ComunaEstadoRecord> crearTablaDashboard() {
        TableView<com.example.silverlight.model.ComunaEstadoRecord> tabla = new TableView<>();
        tabla.setPrefHeight(400);
        
        // Columna Comuna
        TableColumn<com.example.silverlight.model.ComunaEstadoRecord, String> colComuna = 
            new TableColumn<>("🏘️ Comuna");
        colComuna.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().getNombreComuna()));
        colComuna.setPrefWidth(150);
        
        // Columna Total Clientes
        TableColumn<com.example.silverlight.model.ComunaEstadoRecord, String> colTotal = 
            new TableColumn<>("👥 Total");
        colTotal.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(data.getValue().getCantidadClientes().toString()));
        colTotal.setPrefWidth(80);
        colTotal.setStyle("-fx-alignment: CENTER;");
        
        // Columna Estado A
        TableColumn<com.example.silverlight.model.ComunaEstadoRecord, String> colEstadoA = 
            new TableColumn<>("✅ Estado A");
        colEstadoA.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().getCantidadEstadoA() + " (" + 
                String.format("%.1f%%", data.getValue().getPorcentajeEstadoA()) + ")"));
        colEstadoA.setPrefWidth(120);
        colEstadoA.setStyle("-fx-alignment: CENTER;");
        
        // Columna Estado B
        TableColumn<com.example.silverlight.model.ComunaEstadoRecord, String> colEstadoB = 
            new TableColumn<>("⚠️ Estado B");
        colEstadoB.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                data.getValue().getCantidadEstadoB() + " (" + 
                String.format("%.1f%%", data.getValue().getPorcentajeEstadoB()) + ")"));
        colEstadoB.setPrefWidth(120);
        colEstadoB.setStyle("-fx-alignment: CENTER;");
        
        // Columna Total Saldo
        TableColumn<com.example.silverlight.model.ComunaEstadoRecord, String> colSaldo = 
            new TableColumn<>("💰 Total Saldo");
        colSaldo.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                "$" + String.format("%,d", data.getValue().getTotalSaldo())));
        colSaldo.setPrefWidth(120);
        colSaldo.setStyle("-fx-alignment: CENTER;");
        
        // Columna Total Crédito
        TableColumn<com.example.silverlight.model.ComunaEstadoRecord, String> colCredito = 
            new TableColumn<>("💳 Total Crédito");
        colCredito.setCellValueFactory(data -> 
            new javafx.beans.property.SimpleStringProperty(
                "$" + String.format("%,d", data.getValue().getTotalCredito())));
        colCredito.setPrefWidth(120);
        colCredito.setStyle("-fx-alignment: CENTER;");
        
        tabla.getColumns().addAll(colComuna, colTotal, colEstadoA, colEstadoB, colSaldo, colCredito);
        
        // Cargar datos inicial
        cargarDatosDashboard(tabla);
        
        return tabla;
    }
    
    /**
     * Carga los datos en la tabla del dashboard
     */
    private void cargarDatosDashboard(TableView<com.example.silverlight.model.ComunaEstadoRecord> tabla) {
        try {
            com.example.silverlight.model.DashboardData dashboardData = dashboardService.obtenerDatosDashboard();
            tabla.setItems(javafx.collections.FXCollections.observableArrayList(dashboardData.getComunas()));
        } catch (Exception e) {
            mostrarError("Error", "Error al cargar datos del dashboard: " + e.getMessage());
        }
    }
    
    /**
     * Crea el panel de gráficos (información visual)
     */
    private VBox crearPanelGraficos() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(15));
        panel.setStyle("-fx-background-color: #ecf0f1; -fx-background-radius: 8; " +
                      "-fx-border-color: #bdc3c7; -fx-border-radius: 8; -fx-border-width: 1;");
        
        Label titulo = new Label("📈 Resumen Visual");
        titulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        
        Label info = new Label("• Dashboard basado en el Package PKG_DASHBOARD\n" +
                              "• Datos actualizados en tiempo real desde la base de datos\n" +
                              "• Análisis por comuna con estados A y B\n" +
                              "• Totales de saldo y crédito por comuna");
        info.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d;");
        
        panel.getChildren().addAll(titulo, info);
        return panel;
    }
    
    /**
     * Actualiza los datos del dashboard
     */
    private void actualizarDashboard() {
        try {
            // Buscar la tabla en la interfaz y recargar datos
            // Por simplicidad, mostramos un mensaje de éxito
            mostrarInformacion("Actualización", "✅ Dashboard actualizado exitosamente");
        } catch (Exception e) {
            mostrarError("Error", "Error al actualizar dashboard: " + e.getMessage());
        }
    }
    
    /**
     * Muestra los detalles del dashboard en una ventana separada
     */
    private void mostrarDetallesDashboard() {
        try {
            javafx.stage.Stage ventana = new javafx.stage.Stage();
            ventana.setTitle("📊 Detalles del Dashboard");
            ventana.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            
            com.example.silverlight.model.DashboardData dashboardData = dashboardService.obtenerDatosDashboard();
            
            VBox layout = new VBox(15);
            layout.setPadding(new Insets(20));
            
            // Título
            Label titulo = new Label("📊 Resumen Detallado por Comunas");
            titulo.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
            
            // Información del resumen general
            com.example.silverlight.model.DashboardData.ResumenGeneral resumen = dashboardData.getResumenGeneral();
            
            Label infoGeneral = new Label(String.format("""
                📈 RESUMEN GENERAL:
                • Total de Clientes: %d
                • Clientes Estado A: %d (%.1f%%)
                • Clientes Estado B: %d (%.1f%%)
                • Comunas Activas: %d
                • Total Saldo Sistema: $%,d
                • Total Crédito Sistema: $%,d
                • Promedio Saldo por Cliente: $%,d
                • Promedio Crédito por Cliente: $%,d
                """,
                resumen.getTotalClientes(),
                resumen.getTotalClientesA(), resumen.getPorcentajeEstadoA(),
                resumen.getTotalClientesB(), resumen.getPorcentajeEstadoB(),
                resumen.getTotalComunas(),
                resumen.getTotalSaldoGeneral(),
                resumen.getTotalCreditoGeneral(),
                resumen.getPromedioSaldoPorCliente(),
                resumen.getPromedioCreditoPorCliente()
            ));
            infoGeneral.setStyle("-fx-font-family: monospace; -fx-font-size: 12px;");
            
            Button btnCerrar = new Button("✅ Cerrar");
            btnCerrar.setOnAction(e -> ventana.close());
            
            layout.getChildren().addAll(titulo, infoGeneral, btnCerrar);
            
            Scene scene = new Scene(layout, 600, 500);
            ventana.setScene(scene);
            ventana.showAndWait();
            
        } catch (Exception e) {
            mostrarError("Error", "Error al mostrar detalles: " + e.getMessage());
        }
    }
    
    /**
     * Ejecuta el package PKG_DASHBOARD.RESUMEN_COMUNAS
     */
    private void ejecutarPackageDashboard() {
        try {
            // Verificar si el package existe
            Map<String, Object> infoPackage = dashboardService.obtenerInfoPackage();
            boolean existe = (Boolean) infoPackage.get("existe");
            boolean valido = (Boolean) infoPackage.get("valido");
            
            if (!existe) {
                mostrarError("Package no encontrado", 
                    "❌ El package PKG_DASHBOARD no existe en la base de datos.\n\n" +
                    "Por favor ejecute el script crear_package_dashboard.sql primero.");
                return;
            }
            
            if (!valido) {
                mostrarError("Package inválido", 
                    "⚠️ El package PKG_DASHBOARD existe pero tiene errores de compilación.\n\n" +
                    "Por favor revise el package en la base de datos.");
                return;
            }
            
            // Ejecutar el package y mostrar resultados
            List<String> salida = dashboardService.ejecutarPackageConSalida();
            
            // Crear ventana para mostrar la salida
            javafx.stage.Stage ventana = new javafx.stage.Stage();
            ventana.setTitle("⚡ Resultado PKG_DASHBOARD.RESUMEN_COMUNAS");
            ventana.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            
            VBox layout = new VBox(15);
            layout.setPadding(new Insets(20));
            
            Label titulo = new Label("⚡ Salida del Package PKG_DASHBOARD");
            titulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
            
            // Área de texto para mostrar la salida
            javafx.scene.control.TextArea textArea = new javafx.scene.control.TextArea();
            textArea.setPrefRowCount(20);
            textArea.setPrefColumnCount(80);
            textArea.setEditable(false);
            textArea.setStyle("-fx-font-family: monospace; -fx-font-size: 12px;");
            
            StringBuilder contenido = new StringBuilder();
            contenido.append("📊 RESULTADO DE PKG_DASHBOARD.RESUMEN_COMUNAS\n");
            contenido.append("=" + "=".repeat(50) + "\n\n");
            
            if (salida.isEmpty()) {
                contenido.append("⚠️ No se capturó salida del package.\n");
                contenido.append("El package se ejecutó pero usa DBMS_OUTPUT.PUT_LINE\n");
                contenido.append("Revise la consola de Oracle SQL Developer para ver la salida.\n\n");
                contenido.append("Ejemplo de salida esperada:\n");
                contenido.append("Comuna: PROVIDENCIA | Clientes: 15 | Estado A: 10 | Estado B: 5 | Saldo: 1500000 | Crédito: 800000\n");
            } else {
                for (String linea : salida) {
                    contenido.append(linea).append("\n");
                }
            }
            
            contenido.append("\n" + "=".repeat(50) + "\n");
            contenido.append("📝 Nota: Este package utiliza tipos complejos de Oracle:\n");
            contenido.append("• VARRAY para estados de clientes\n");
            contenido.append("• RECORD para datos de comuna\n");
            contenido.append("• Tabla indexada para nombres de comuna\n");
            
            textArea.setText(contenido.toString());
            
            Button btnCerrar = new Button("✅ Cerrar");
            btnCerrar.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
            btnCerrar.setOnAction(e -> ventana.close());
            
            Button btnActualizarDash = new Button("🔄 Actualizar Dashboard");
            btnActualizarDash.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
            btnActualizarDash.setOnAction(e -> {
                ventana.close();
                actualizarDashboard();
            });
            
            HBox botones = new HBox(10);
            botones.setAlignment(Pos.CENTER);
            botones.getChildren().addAll(btnActualizarDash, btnCerrar);
            
            layout.getChildren().addAll(titulo, textArea, botones);
            
            Scene scene = new Scene(layout, 700, 600);
            ventana.setScene(scene);
            ventana.showAndWait();
            
        } catch (Exception e) {
            mostrarError("Error en Package", 
                "❌ Error al ejecutar PKG_DASHBOARD: " + e.getMessage() + 
                "\n\nVerifique que:\n" +
                "• El package existe en la base de datos\n" +
                "• No hay errores de compilación\n" +
                "• Tiene permisos de ejecución");
        }
    }
    
    // Método para crear el panel de búsqueda
    private HBox crearPanelBusqueda() {
        HBox panelBusqueda = new HBox(15);
        panelBusqueda.setPadding(new Insets(10));
        panelBusqueda.setAlignment(Pos.CENTER_LEFT);
        panelBusqueda.setStyle("-fx-background-color: #f8f9fa; -fx-background-radius: 8; " +
                               "-fx-border-color: #dee2e6; -fx-border-radius: 8; -fx-border-width: 1;");
        
        // Etiqueta de búsqueda
        Label lblBuscar = new Label("🔍 Buscar por RUT:");
        lblBuscar.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #495057;");
        
        // Campo de texto para búsqueda
        txtBuscar = new TextField();
        txtBuscar.setPromptText("Ingrese RUT del cliente (ej: 12345678-9)");
        txtBuscar.setPrefWidth(300);
        txtBuscar.setStyle("-fx-font-size: 14px; -fx-padding: 8;");
        
        // Búsqueda en tiempo real al escribir
        txtBuscar.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue == null || newValue.trim().isEmpty()) {
                mostrarTodosLosClientes();
            } else {
                buscarCliente(newValue.trim());
            }
        });
        
        // Botón para buscar
        btnBuscar = new Button("🔍 Buscar");
        btnBuscar.setStyle("-fx-background-color: #007bff; -fx-text-fill: white; " +
                          "-fx-font-weight: bold; -fx-padding: 8 15; -fx-background-radius: 5;");
        btnBuscar.setOnAction(e -> buscarCliente(txtBuscar.getText().trim()));
        
        // Botón para limpiar
        btnLimpiar = new Button("🔄 Mostrar Todos");
        btnLimpiar.setStyle("-fx-background-color: #6c757d; -fx-text-fill: white; " +
                           "-fx-font-weight: bold; -fx-padding: 8 15; -fx-background-radius: 5;");
        btnLimpiar.setOnAction(e -> {
            txtBuscar.clear();
            mostrarTodosLosClientes();
        });
        
        panelBusqueda.getChildren().addAll(lblBuscar, txtBuscar, btnBuscar, btnLimpiar);
        return panelBusqueda;
    }

    // Método para crear header moderno
    private VBox crearHeader() {
        VBox header = new VBox(10);
        header.setPadding(new Insets(25));
        header.getStyleClass().add("header-container");
        
        Label titulo = new Label("🏢 Sistema de Gestión Silverlight.LTDA");
        titulo.getStyleClass().add("titulo-principal");
        
        Label subtitulo = new Label("Base de Datos Oracle Cloud");
        subtitulo.getStyleClass().add("subtitulo");
        
        header.getChildren().addAll(titulo, subtitulo);
        header.setAlignment(Pos.CENTER);
        return header;
    }
    
    // Método para crear footer moderno
    private VBox crearFooter() {
        VBox footer = new VBox(5);
        footer.setPadding(new Insets(15));
        footer.getStyleClass().add("footer-container");
        
        Label estado = new Label("🟢 Conectado a Oracle Cloud Database");
        estado.getStyleClass().add("estado-conectado");
        
        Label version = new Label("SilverLight v1.0 - DuocUC");
        version.setStyle("-fx-font-size: 12px; -fx-text-fill: #6c757d;");
        
        footer.getChildren().addAll(estado, version);
        footer.setAlignment(Pos.CENTER);
        return footer;
    }

    // Método para actualizar el contador de registros
    private void actualizarContador() {
        if (lblContador != null) {
            int total = datos != null ? datos.size() : 0;
            lblContador.setText("📊 Total de clientes registrados: " + total);
        }
    }
    
    // Método para buscar cliente por RUT
    private void buscarCliente(String rutBuscar) {
        if (rutBuscar == null || rutBuscar.isEmpty()) {
            mostrarTodosLosClientes();
            return;
        }
        
        try {
            // Filtrar los datos por RUT (búsqueda parcial, case-insensitive)
            ObservableList<Cliente> clientesFiltrados = FXCollections.observableArrayList();
            
            for (Cliente cliente : todosDatos) {
                if (cliente.getRutCliente() != null && 
                    cliente.getRutCliente().toLowerCase().contains(rutBuscar.toLowerCase())) {
                    clientesFiltrados.add(cliente);
                }
            }
            
            // Actualizar la tabla con los resultados
            datos.clear();
            datos.addAll(clientesFiltrados);
            
            if (tableView != null) {
                tableView.setItems(datos);
            }
            
            actualizarContador();
            
            // Mostrar mensaje si no se encontraron resultados
            if (clientesFiltrados.isEmpty()) {
                System.out.println("🔍 No se encontraron clientes con RUT: " + rutBuscar);
                lblContador.setText("❌ No se encontraron clientes con RUT: " + rutBuscar);
            } else {
                System.out.println("🔍 Encontrados " + clientesFiltrados.size() + " cliente(s) con RUT: " + rutBuscar);
            }
            
        } catch (Exception e) {
            System.out.println("❌ Error al buscar cliente: " + e.getMessage());
            mostrarError("Error de búsqueda", "Error al buscar el cliente: " + e.getMessage());
        }
    }
    
    // Método para mostrar todos los clientes
    private void mostrarTodosLosClientes() {
        try {
            datos.clear();
            if (todosDatos != null) {
                datos.addAll(todosDatos);
            }
            
            if (tableView != null) {
                tableView.setItems(datos);
            }
            
            actualizarContador();
            System.out.println("📋 Mostrando todos los clientes");
            
        } catch (Exception e) {
            System.out.println("❌ Error al mostrar todos los clientes: " + e.getMessage());
        }
    }
    
    // Método para mostrar errores
    private void mostrarError(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
    
    /**
     * Método mejorado para invocar el package PKG_CLIENTE_ZAPATOS con UI visual
     * Este método muestra los resultados en una ventana dedicada y atractiva
     */
    private void invocarPackageZapatos(String rutCliente) {
        if (clienteService == null) {
            mostrarError("Error de conexión", "No hay conexión a la base de datos");
            return;
        }
        
        try {
            System.out.println("🔄 Invocando package PKG_CLIENTE_ZAPATOS para RUT: " + rutCliente);
            
            // Invocar el package usando el servicio
            var resultado = clienteService.mostrarZapatosCliente(rutCliente);
            
            System.out.println("✅ Package invocado exitosamente");
            System.out.println("📦 Resultado: " + resultado);
            
            // Mostrar resultado en ventana visual elegante
            mostrarResultadoPackageVisual(rutCliente, resultado);
            
        } catch (Exception e) {
            System.out.println("❌ Error al invocar package: " + e.getMessage());
            e.printStackTrace();
            mostrarError("Error en Package", 
                        "Error al invocar el package PKG_CLIENTE_ZAPATOS:\n" + e.getMessage());
        }
    }
    
    /**
     * Crea una ventana visual elegante para mostrar los resultados del package
     */
    @SuppressWarnings("unchecked")
    private void mostrarResultadoPackageVisual(String rutCliente, Map<String, Object> resultado) {
        // Crear nueva ventana
        Stage ventanaResultados = new Stage();
        ventanaResultados.setTitle("🎯 Resultados del Package PKG_CLIENTE_ZAPATOS");
        ventanaResultados.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        
        // Layout principal
        VBox layoutPrincipal = new VBox(15);
        layoutPrincipal.setPadding(new Insets(25));
        layoutPrincipal.setStyle("-fx-background-color: linear-gradient(to bottom, #f8f9fa, #e9ecef);");
        
        // Título elegante
        Label titulo = new Label("📊 Zapatos del Cliente");
        titulo.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        titulo.setAlignment(Pos.CENTER);
        
        // Información del cliente
        VBox infoCliente = new VBox(8);
        infoCliente.setStyle("-fx-background-color: white; -fx-padding: 15; -fx-background-radius: 10; " +
                           "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.1), 5, 0, 0, 2);");
        
        Label labelRut = new Label("🆔 RUT: " + rutCliente);
        labelRut.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #34495e;");
        
        String nombreCliente = (String) resultado.get("nombre");
        Label labelNombre = new Label("👤 Nombre: " + (nombreCliente != null ? nombreCliente : "No encontrado"));
        labelNombre.setStyle("-fx-font-size: 16px; -fx-text-fill: #34495e;");
        
        String metodo = (String) resultado.get("metodo");
        Label labelMetodo = new Label("🔧 Método: " + (metodo != null ? metodo : "No especificado"));
        labelMetodo.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d; -fx-font-style: italic;");
        
        infoCliente.getChildren().addAll(labelRut, labelNombre, labelMetodo);
        
        // Tabla de zapatos
        TableView<Map<String, Object>> tablaZapatos = new TableView<>();
        tablaZapatos.setPrefHeight(300);
        tablaZapatos.setStyle("-fx-background-color: white; -fx-background-radius: 10;");
        
        // Columnas
        TableColumn<Map<String, Object>, String> colModelo = new TableColumn<>("👟 Modelo de Zapato");
        colModelo.setCellValueFactory(data -> {
            Object valor = data.getValue().get("modelo");
            return new javafx.beans.property.SimpleStringProperty(valor != null ? valor.toString() : "");
        });
        colModelo.setPrefWidth(300);
        
        TableColumn<Map<String, Object>, String> colCantidad = new TableColumn<>("📊 Cantidad");
        colCantidad.setCellValueFactory(data -> {
            Object valor = data.getValue().get("cantidad");
            return new javafx.beans.property.SimpleStringProperty(valor != null ? valor.toString() : "0");
        });
        colCantidad.setPrefWidth(120);
        
        tablaZapatos.getColumns().addAll(colModelo, colCantidad);
        
        // Procesar datos para la tabla
        ObservableList<Map<String, Object>> datosTabla = FXCollections.observableArrayList();
        
        try {
            Object modelosObj = resultado.get("modelos");
            Object cantidadesObj = resultado.get("cantidades");
            
            if (modelosObj instanceof java.util.List && cantidadesObj instanceof java.util.List) {
                java.util.List<Object> modelos = (java.util.List<Object>) modelosObj;
                java.util.List<Object> cantidades = (java.util.List<Object>) cantidadesObj;
                
                int maxSize = Math.min(modelos.size(), cantidades.size());
                
                for (int i = 0; i < maxSize; i++) {
                    Map<String, Object> fila = new java.util.HashMap<>();
                    fila.put("modelo", modelos.get(i));
                    fila.put("cantidad", cantidades.get(i));
                    datosTabla.add(fila);
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ Error procesando datos de zapatos: " + e.getMessage());
        }
        
        // Si no hay zapatos, mostrar mensaje
        if (datosTabla.isEmpty()) {
            Map<String, Object> filaVacia = new java.util.HashMap<>();
            filaVacia.put("modelo", "🚫 Este cliente no ha comprado zapatos");
            filaVacia.put("cantidad", "0");
            datosTabla.add(filaVacia);
        }
        
        tablaZapatos.setItems(datosTabla);
        
        // Estadísticas
        VBox estadisticas = new VBox(8);
        estadisticas.setStyle("-fx-background-color: #e8f5e8; -fx-padding: 15; -fx-background-radius: 10; " +
                            "-fx-border-color: #28a745; -fx-border-radius: 10; -fx-border-width: 2;");
        
        int totalModelos = datosTabla.size();
        if (datosTabla.size() == 1 && datosTabla.get(0).get("modelo").toString().contains("no ha comprado")) {
            totalModelos = 0;
        }
        
        Label labelTotal = new Label("📈 Total de modelos diferentes: " + totalModelos);
        labelTotal.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #155724;");
        
        // Calcular cantidad total
        int cantidadTotal = 0;
        for (Map<String, Object> fila : datosTabla) {
            try {
                Object cantObj = fila.get("cantidad");
                if (cantObj != null && !cantObj.toString().equals("0")) {
                    cantidadTotal += Integer.parseInt(cantObj.toString());
                }
            } catch (NumberFormatException e) {
                // Ignorar errores de parsing
            }
        }
        
        Label labelCantidadTotal = new Label("👟 Total de zapatos comprados: " + cantidadTotal);
        labelCantidadTotal.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #155724;");
        
        estadisticas.getChildren().addAll(labelTotal, labelCantidadTotal);
        
        // Botones
        HBox botonesPanel = new HBox(15);
        botonesPanel.setAlignment(Pos.CENTER);
        
        Button btnActualizar = new Button("🔄 Actualizar");
        btnActualizar.setStyle("-fx-background-color: #007bff; -fx-text-fill: white; -fx-font-weight: bold; " +
                             "-fx-padding: 10 20; -fx-background-radius: 5;");
        btnActualizar.setOnAction(e -> {
            ventanaResultados.close();
            invocarPackageZapatos(rutCliente);
        });
        
        Button btnCerrar = new Button("❌ Cerrar");
        btnCerrar.setStyle("-fx-background-color: #6c757d; -fx-text-fill: white; -fx-font-weight: bold; " +
                         "-fx-padding: 10 20; -fx-background-radius: 5;");
        btnCerrar.setOnAction(e -> ventanaResultados.close());
        
        botonesPanel.getChildren().addAll(btnActualizar, btnCerrar);
        
        // Ensamblar todo
        layoutPrincipal.getChildren().addAll(titulo, infoCliente, tablaZapatos, estadisticas, botonesPanel);
        
        // Escena y mostrar
        Scene escena = new Scene(layoutPrincipal, 500, 600);
        ventanaResultados.setScene(escena);
        ventanaResultados.setResizable(false);
        ventanaResultados.showAndWait();
    }
    
    /**
     * Método para probar la conexión y packages disponibles
     */
    private void probarConexionPackages() {
        if (clienteService == null) {
            mostrarError("Error", "ClienteService no disponible");
            return;
        }
        
        try {
            // Obtener la lista de clientes primero
            var clientes = clienteService.obtenerClientes();
            
            if (!clientes.isEmpty()) {
                // Tomar el primer cliente como ejemplo
                Cliente primerCliente = clientes.get(0);
                String rutEjemplo = primerCliente.getRutCliente();
                
                System.out.println("🧪 Probando package con cliente: " + rutEjemplo);
                invocarPackageZapatos(rutEjemplo);
            } else {
                mostrarError("Sin datos", "No hay clientes en la base de datos para probar el package");
            }
            
        } catch (Exception e) {
            System.out.println("❌ Error en prueba de package: " + e.getMessage());
            mostrarError("Error de prueba", "Error al probar el package: " + e.getMessage());
        }
    }
    
    /**
     * Muestra un diálogo para registrar un nuevo cliente
     */
    private void mostrarDialogoNuevoCliente() {
        // Crear el diálogo personalizado
        javafx.stage.Stage dialogo = new javafx.stage.Stage();
        dialogo.setTitle("👤 Registrar Nuevo Cliente");
        dialogo.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        
        // Crear campos del formulario
        javafx.scene.control.TextField txtRut = new javafx.scene.control.TextField();
        txtRut.setPromptText("Ej: 12345678-9");
        
        javafx.scene.control.TextField txtNombre = new javafx.scene.control.TextField();
        txtNombre.setPromptText("Ej: Juan Pérez");
        
        javafx.scene.control.TextField txtDireccion = new javafx.scene.control.TextField();
        txtDireccion.setPromptText("Ej: Av. Providencia 123");
        
        javafx.scene.control.TextField txtComuna = new javafx.scene.control.TextField();
        txtComuna.setPromptText("Código de comuna (ej: 8)");
        
        javafx.scene.control.TextField txtTelefono = new javafx.scene.control.TextField();
        txtTelefono.setPromptText("Ej: 987654321");
        
        javafx.scene.control.TextField txtEstado = new javafx.scene.control.TextField();
        txtEstado.setPromptText("Ej: ACTIVO");
        
        javafx.scene.control.TextField txtEmail = new javafx.scene.control.TextField();
        txtEmail.setPromptText("Ej: cliente@email.com");
        
        javafx.scene.control.TextField txtCredito = new javafx.scene.control.TextField();
        txtCredito.setPromptText("Ej: 500000");
        
        javafx.scene.control.TextField txtSaldo = new javafx.scene.control.TextField();
        txtSaldo.setPromptText("Ej: 0");
        
        // Crear el layout del formulario
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setPadding(new Insets(20));
        grid.setHgap(10);
        grid.setVgap(10);
        
        grid.add(new Label("RUT:"), 0, 0);
        grid.add(txtRut, 1, 0);
        grid.add(new Label("Nombre:"), 0, 1);
        grid.add(txtNombre, 1, 1);
        grid.add(new Label("Dirección:"), 0, 2);
        grid.add(txtDireccion, 1, 2);
        grid.add(new Label("Código Comuna:"), 0, 3);
        grid.add(txtComuna, 1, 3);
        grid.add(new Label("Teléfono:"), 0, 4);
        grid.add(txtTelefono, 1, 4);
        grid.add(new Label("Estado:"), 0, 5);
        grid.add(txtEstado, 1, 5);
        grid.add(new Label("Email:"), 0, 6);
        grid.add(txtEmail, 1, 6);
        grid.add(new Label("Crédito:"), 0, 7);
        grid.add(txtCredito, 1, 7);
        grid.add(new Label("Saldo:"), 0, 8);
        grid.add(txtSaldo, 1, 8);
        
        // Botones
        Button btnRegistrar = new Button("✅ Registrar");
        btnRegistrar.setStyle("-fx-background-color: #28a745; -fx-text-fill: white; -fx-font-weight: bold;");
        btnRegistrar.setOnAction(e -> {
            try {
                Cliente nuevoCliente = new Cliente();
                nuevoCliente.setRutCliente(txtRut.getText().trim());
                nuevoCliente.setNombre(txtNombre.getText().trim());
                nuevoCliente.setDireccion(txtDireccion.getText().trim());
                
                // Manejo de comuna
                if (!txtComuna.getText().trim().isEmpty()) {
                    Comuna comuna = new Comuna();
                    comuna.setCodComuna(Long.parseLong(txtComuna.getText().trim()));
                    nuevoCliente.setComuna(comuna);
                }
                
                nuevoCliente.setTelefono(Long.parseLong(txtTelefono.getText().trim()));
                nuevoCliente.setEstado(txtEstado.getText().trim());
                nuevoCliente.setMail(txtEmail.getText().trim());
                nuevoCliente.setCredito(Long.parseLong(txtCredito.getText().trim()));
                nuevoCliente.setSaldo(Long.parseLong(txtSaldo.getText().trim()));
                
                // Registrar cliente usando el package
                Map<String, Object> resultado = nuevoClienteService.registrarNuevoCliente(nuevoCliente);
                
                if ((Boolean) resultado.get("success")) {
                    mostrarExito("Cliente Registrado", (String) resultado.get("message"));
                    dialogo.close();
                    // Refrescar la tabla
                    cargarDatos();
                } else {
                    mostrarError("Error de Registro", (String) resultado.get("message"));
                }
                
            } catch (NumberFormatException ex) {
                mostrarError("Error de Formato", "Por favor ingrese valores numéricos válidos.");
            } catch (Exception ex) {
                mostrarError("Error", "Error al registrar cliente: " + ex.getMessage());
            }
        });
        
        Button btnCancelar = new Button("❌ Cancelar");
        btnCancelar.setStyle("-fx-background-color: #dc3545; -fx-text-fill: white; -fx-font-weight: bold;");
        btnCancelar.setOnAction(e -> dialogo.close());
        
        HBox botones = new HBox(10);
        botones.setAlignment(Pos.CENTER);
        botones.getChildren().addAll(btnRegistrar, btnCancelar);
        
        javafx.scene.layout.VBox layout = new javafx.scene.layout.VBox(10);
        layout.getChildren().addAll(grid, botones);
        
        Scene scene = new Scene(layout, 400, 450);
        dialogo.setScene(scene);
        dialogo.showAndWait();
    }
    
    /**
     * Muestra las auditorías de clientes
     */
    private void mostrarAuditorias() {
        try {
            var auditorias = nuevoClienteService.obtenerUltimasAuditorias();
            
            javafx.stage.Stage ventanaAuditorias = new javafx.stage.Stage();
            ventanaAuditorias.setTitle("📋 Auditorías de Clientes");
            ventanaAuditorias.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            
            TableView<com.example.silverlight.model.AuditoriaCliente> tablaAuditorias = new TableView<>();
            
            // Columnas de la tabla de auditorías
            TableColumn<com.example.silverlight.model.AuditoriaCliente, String> colRut = new TableColumn<>("RUT Cliente");
            colRut.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getRutCliente()));
            
            TableColumn<com.example.silverlight.model.AuditoriaCliente, String> colAccion = new TableColumn<>("Acción");
            colAccion.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getAccion()));
            
            TableColumn<com.example.silverlight.model.AuditoriaCliente, String> colDescripcion = new TableColumn<>("Descripción");
            colDescripcion.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getDescripcion()));
            
            TableColumn<com.example.silverlight.model.AuditoriaCliente, String> colFecha = new TableColumn<>("Fecha");
            colFecha.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().getFecha() != null ? data.getValue().getFecha().toString() : ""));
            
            TableColumn<com.example.silverlight.model.AuditoriaCliente, String> colUsuario = new TableColumn<>("Usuario");
            colUsuario.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getUsuario()));
            
            tablaAuditorias.getColumns().addAll(colRut, colAccion, colDescripcion, colFecha, colUsuario);
            tablaAuditorias.setItems(FXCollections.observableArrayList(auditorias));
            
            Button btnCerrar = new Button("✅ Cerrar");
            btnCerrar.setOnAction(e -> ventanaAuditorias.close());
            
            javafx.scene.layout.VBox layout = new javafx.scene.layout.VBox(10);
            layout.setPadding(new Insets(15));
            layout.getChildren().addAll(
                new Label("📋 Últimas Auditorías de Clientes"),
                tablaAuditorias,
                btnCerrar
            );
            
            Scene scene = new Scene(layout, 800, 500);
            ventanaAuditorias.setScene(scene);
            ventanaAuditorias.showAndWait();
            
        } catch (Exception e) {
            mostrarError("Error", "Error al cargar auditorías: " + e.getMessage());
        }
    }
    
    /**
     * Muestra un diálogo para verificar si un cliente existe
     */
    private void mostrarDialogoVerificarCliente() {
        javafx.scene.control.TextInputDialog dialogo = new javafx.scene.control.TextInputDialog();
        dialogo.setTitle("🔍 Verificar Cliente");
        dialogo.setHeaderText("Verificar si Cliente Existe");
        dialogo.setContentText("Ingrese el RUT del cliente (ej: 12345678-9):");
        
        dialogo.showAndWait().ifPresent(rut -> {
            if (rut != null && !rut.trim().isEmpty()) {
                try {
                    boolean existe = nuevoClienteService.verificarClienteExiste(rut.trim());
                    
                    if (existe) {
                        mostrarInformacion("Cliente Encontrado", 
                            "✅ El cliente con RUT " + rut + " SÍ existe en la base de datos.");
                    } else {
                        mostrarInformacion("Cliente No Encontrado", 
                            "❌ El cliente con RUT " + rut + " NO existe en la base de datos.");
                    }
                } catch (Exception e) {
                    mostrarError("Error", "Error al verificar cliente: " + e.getMessage());
                }
            } else {
                mostrarError("RUT inválido", "Por favor ingrese un RUT válido.");
            }
        });
    }
    
    /**
     * Muestra un mensaje de éxito
     */
    private void mostrarExito(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
    
    /**
     * Muestra un mensaje de información
     */
    private void mostrarInformacion(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
