package de.prob2.ui.dataimport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import de.prob2.ui.config.FileChooserManager;
import de.prob2.ui.dataimport.nativecadimport.NativeCadParserFacade;
import de.prob2.ui.internal.I18n;
import de.prob2.ui.internal.StageManager;
import de.prob2.ui.project.ProjectManager;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.stage.FileChooser;

@Singleton
public final class CADDataImportDialog extends DataImportDialog {
    public class ImportSettings {
        public boolean doAlwaysIncludeMinMax;
    }

    CheckBox cbAlwaysIncludeMinMax;

    private final ProjectManager projectManager;
    private NativeCadParserFacade nativeCadParserFacade;
    
    @Inject
    public CADDataImportDialog(FileChooserManager fileChooserManager, I18n i18n, StageManager stageManager,
            ProjectManager projectManager, NativeCadParserFacade nativeCadParserFacade) {
        super(fileChooserManager, i18n, stageManager, ImportType.CAD);
        this.projectManager = projectManager;
        this.nativeCadParserFacade = nativeCadParserFacade;
        stageManager.loadFXML(this, "data_import_dialog.fxml");
    }
    
    @FXML
    @Override
    public void initialize() {
        super.initialize();
        this.version.setText("LibraryCAD");
        this.cbAlwaysIncludeMinMax = new CheckBox(i18n.translate("dataimport.nativecad.alwaysIncludeMinMax"));
        this.dialogOptions.getChildren().add(this.cbAlwaysIncludeMinMax);
    }
    
    
    @Override
    void importImplementation() {
        try {
            ImportSettings settings = new ImportSettings();
            settings.doAlwaysIncludeMinMax = cbAlwaysIncludeMinMax.selectedProperty().get();
            String importMch = nativeCadParserFacade.parseToClassicalB(file.get().toPath(), settings);
            Path generated = directory.get().resolve(machineName.get() + ".mch");
            Files.write(generated, importMch.getBytes());
            Platform.runLater(() -> {
                projectManager.openFile(generated);
                this.close();
            });
        } catch (IOException ex) {
            Platform.runLater(() -> {
                Alert alert = stageManager.makeExceptionAlert(ex, "dataimport.dialog.error.failed",
                        "dataimport.dialog.error.failed.content");
                alert.initOwner(this);
                alert.showAndWait();
            });
        }
    }
    
        @FXML
        @Override
        public void selectFile() {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle(i18n.translate("dataimport.dialog.fileChooser.title"));
            for (String ext : NativeCadParserFacade.getSupportedFileExtensions())
            {
                fileChooser.getExtensionFilters().add(fileChooserManager.getExtensionFilter("common.fileChooser.fileTypes." + ext, ext));
            }
            Path path = fileChooserManager.showOpenFileChooser(fileChooser, FileChooserManager.Kind.DATA_IMPORT, stageManager.getCurrent());
            if (path != null) {
                file.set(path.toFile());
            }
        }
}
