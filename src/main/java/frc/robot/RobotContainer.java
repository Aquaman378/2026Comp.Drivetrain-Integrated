
package frc.robot;

import static edu.wpi.first.units.Units.*;

import com.ctre.phoenix6.swerve.SwerveModule.DriveRequestType;
import com.ctre.phoenix6.swerve.SwerveRequest;

import edu.wpi.first.math.geometry.Rotation2d;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;

import frc.robot.generated.TunerConstants;
import frc.robot.subsystems.CommandSwerveDrivetrain;
import frc.robot.subsystems.Feeder;
import frc.robot.subsystems.Floor;
import frc.robot.subsystems.Hanger;
import frc.robot.subsystems.Intake;
import frc.robot.subsystems.Shooter;

public class RobotContainer {

    // =====================================
    // DRIVETRAIN SETTINGS
    // =====================================

    private final double MaxSpeed =
        1.0 * TunerConstants.kSpeedAt12Volts.in(MetersPerSecond);

    private final double MaxAngularRate =
        RotationsPerSecond.of(0.75).in(RadiansPerSecond);

    private final SwerveRequest.FieldCentric drive =
        new SwerveRequest.FieldCentric()
            .withDeadband(MaxSpeed * 0.1)
            .withRotationalDeadband(MaxAngularRate * 0.1)
            .withDriveRequestType(DriveRequestType.OpenLoopVoltage);

    private final Telemetry logger = new Telemetry(MaxSpeed);

    // =====================================
    // CONTROLLER
    // =====================================

    private final CommandXboxController driverController =
        new CommandXboxController(0);

    // =====================================
    // SUBSYSTEMS
    // =====================================

    public final CommandSwerveDrivetrain drivetrain =
        TunerConstants.createDrivetrain();

    private final Intake intake = new Intake();
    private final Feeder feeder = new Feeder();
    private final Shooter shooter = new Shooter();
    private final Floor floor = new Floor();
    private final Hanger hanger = new Hanger();

    // =====================================
    // CONSTRUCTOR
    // =====================================

    public RobotContainer() {
        configureButtonBindings();
    }

    // =====================================
    // BUTTON BINDINGS
    // =====================================

    private void configureButtonBindings() {

        // -------------------------------------
        // DRIVETRAIN
        // -------------------------------------

        drivetrain.setDefaultCommand(
            drivetrain.applyRequest(() ->
                drive
                    .withVelocityX(-driverController.getLeftY() * MaxSpeed)
                    .withVelocityY(-driverController.getLeftX() * MaxSpeed)
                    .withRotationalRate(
                        -driverController.getRightX() * MaxAngularRate
                    )
            )
        );

        // Left bumper: Reset field-centric heading
        driverController.leftBumper().onTrue(
            drivetrain.runOnce(drivetrain::seedFieldCentric)
        );

        // -------------------------------------
        // INTAKE
        // -------------------------------------

        // Right trigger: Run intake rollers at 80%
        driverController.rightTrigger()
            .whileTrue(
                Commands.run(
                    () -> intake.setRollers(0.8),
                    intake
                )
            )
            .onFalse(
                Commands.runOnce(
                    intake::stop,
                    intake
                )
            );

        // -------------------------------------
        // SHOOTER
        // -------------------------------------

        // Left trigger: Run shooter at 85%
        driverController.leftTrigger()
            .whileTrue(
                Commands.run(
                    () -> shooter.setSpeed(0.85),
                    shooter
                )
            )
            .onFalse(
                Commands.runOnce(
                    shooter::stop,
                    shooter
                )
            );

        // -------------------------------------
        // FEEDER
        // -------------------------------------

        // A button: Run feeder at 70%
        driverController.a()
            .whileTrue(
                Commands.run(
                    () -> feeder.runFeeder(0.7),
                    feeder
                )
            )
            .onFalse(
                Commands.runOnce(
                    feeder::stop,
                    feeder
                )
            );

        // -------------------------------------
        // FLOOR INTAKE
        // -------------------------------------

        // X button: Run floor intake while held
        driverController.x().whileTrue(
            floor.feedCommand()
        );

        // -------------------------------------
        // HANGER
        // -------------------------------------

        // D-pad UP: Extend hanger to hopper position
        driverController.povUp().onTrue(
            hanger.positionCommand(Hanger.Position.EXTEND_HOPPER)
        );

        // D-pad DOWN: Return hanger to home position
        driverController.povDown().onTrue(
            hanger.positionCommand(Hanger.Position.HOMED)
        );

        // -------------------------------------
        // TELEMETRY
        // -------------------------------------

        drivetrain.registerTelemetry(logger::telemeterize);
    }

    // =====================================
    // AUTONOMOUS
    // =====================================

    public Command getAutonomousCommand() {

        final var idle = new SwerveRequest.Idle();

        return Commands.sequence(

            drivetrain.runOnce(() ->
                drivetrain.seedFieldCentric(Rotation2d.kZero)
            ),

            drivetrain.applyRequest(() ->
                drive
                    .withVelocityX(0.5)
                    .withVelocityY(0)
                    .withRotationalRate(0)
            ).withTimeout(5.0),

            drivetrain.applyRequest(() -> idle)
        );
    }
}
