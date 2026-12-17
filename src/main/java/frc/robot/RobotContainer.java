// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package frc.robot;

import static edu.wpi.first.units.Units.*;

import com.ctre.phoenix6.swerve.SwerveModule.DriveRequestType;
import com.ctre.phoenix6.swerve.SwerveRequest;

import edu.wpi.first.math.geometry.Rotation2d;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;
import edu.wpi.first.wpilibj2.command.button.RobotModeTriggers;

import frc.robot.generated.TunerConstants;
import frc.robot.subsystems.CommandSwerveDrivetrain;
import frc.robot.subsystems.Feeder;
import frc.robot.subsystems.Intake;
import frc.robot.subsystems.Shooter;

/**
 * Central controller and subsystem configuration.
 *
 * Mechanism speeds in this file are conservative bring-up values, not final
 * competition tuning. Verify motor direction with the robot safely supported.
 */
public class RobotContainer {
    private static final double kIntakeSpeed = 0.35;
    private static final double kIntakeReverseSpeed = -0.25;
    private static final double kShooterBringupOutput = 0.35;
    private static final double kFeederSpeed = 0.35;
    private static final double kFeederReverseSpeed = -0.25;

    private final double maxSpeed = TunerConstants.kSpeedAt12Volts.in(MetersPerSecond);
    private final double maxAngularRate = RotationsPerSecond.of(0.75).in(RadiansPerSecond);

    private final SwerveRequest.FieldCentric drive = new SwerveRequest.FieldCentric()
        .withDeadband(maxSpeed * 0.1)
        .withRotationalDeadband(maxAngularRate * 0.1)
        .withDriveRequestType(DriveRequestType.OpenLoopVoltage);

    private final SwerveRequest.SwerveDriveBrake brake = new SwerveRequest.SwerveDriveBrake();\n    private final SwerveRequest.PointWheelsAt point = new SwerveRequest.PointWheelsAt();\n    private final Telemetry logger = new Telemetry(maxSpeed);
    private final CommandXboxController joystick = new CommandXboxController(0);

    public final CommandSwerveDrivetrain drivetrain = TunerConstants.createDrivetrain();

    // Mechanism instances: create each subsystem once and reuse it.
    private final Intake intake = new Intake();
    private final Shooter shooter = new Shooter();
    private final Feeder feeder = new Feeder();

    public RobotContainer() {
        configureBindings();
    }

    private void configureBindings() {
        // Driver controls: left stick translates, right stick rotates.
        drivetrain.setDefaultCommand(
            drivetrain.applyRequest(() ->
                drive.withVelocityX(-joystick.getLeftY() * maxSpeed)
                    .withVelocityY(-joystick.getLeftX() * maxSpeed)
                    .withRotationalRate(-joystick.getRightX() * maxAngularRate)
            )
        );

        // Keep the existing disabled-mode drivetrain behavior.
        final var idle = new SwerveRequest.Idle();
        RobotModeTriggers.disabled().whileTrue(
            drivetrain.applyRequest(() -> idle).ignoringDisable(true)
        );

        // Reset field-centric heading.
        joystick.leftBumper().onTrue(
            drivetrain.runOnce(drivetrain::seedFieldCentric)
        );

        // Mechanism controls. Each command owns its subsystem and stops on release.
        joystick.rightTrigger().whileTrue(
            Commands.startEnd(
                () -> intake.setRollers(kIntakeSpeed),
                () -> intake.setRollers(0.0),
                intake
            )
        );

        joystick.leftTrigger().whileTrue(
            Commands.startEnd(
                () -> intake.setRollers(kIntakeReverseSpeed),
                () -> intake.setRollers(0.0),
                intake
            )
        );

        joystick.rightBumper().whileTrue(
            Commands.startEnd(
                () -> shooter.setSpeed(kShooterBringupOutput),
                () -> shooter.setSpeed(0.0),
                shooter
            )
        );

        joystick.leftBumper().whileTrue(
            Commands.startEnd(
                () -> feeder.runFeeder(kFeederSpeed),
                feeder::stop,
                feeder
            )
        );

        joystick.a().whileTrue(
            Commands.startEnd(
                () -> feeder.runFeeder(kFeederReverseSpeed),
                feeder::stop,
                feeder
            )
        );

        // Hold BACK to interrupt and stop the controlled mechanisms.
        // This command requires all three mechanism subsystems, so it interrupts
        // their active button commands while held.
        joystick.back().whileTrue(
            Commands.run(this::stopMechanisms, intake, shooter, feeder)
        );

        drivetrain.registerTelemetry(logger::telemeterize);
    }

    private void stopMechanisms() {
        intake.stop();
        // Stop the shooter leader only; its two follower motors should remain
        // configured as followers of the leader.
        shooter.setSpeed(0.0);
        feeder.stop();
    }

    public Command getAutonomousCommand() {
        return Commands.sequence(
            drivetrain.runOnce(() -> drivetrain.seedFieldCentric(Rotation2d.kZero)),
            drivetrain.applyRequest(() ->
                drive.withVelocityX(0.5)
                    .withVelocityY(0.0)
                    .withRotationalRate(0.0)
            ).withTimeout(5.0),
            drivetrain.applyRequest(() -> new SwerveRequest.Idle())
        );
    }
}
