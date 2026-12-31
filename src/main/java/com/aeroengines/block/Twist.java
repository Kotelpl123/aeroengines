package com.aeroengines.block;

import com.aeroengines.Config;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.Gyroscope;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import org.joml.Vector3d;

/**
 * What turns in an engine, and what it turns, twists the craft: the air that a propeller throws round pushes back on it, and
 * a fast rotor answers a turn with another one, a quarter of a turn further round. Torques are in the craft's own axes and in
 * Sable's units, tonnes times m²/s².
 */
final class Twist {
    /** Create's shafts turn ten times slower than the real ones. */
    private static final double REAL_SPEED = 10;

    private Twist() {
    }

    /** The torque on the craft from all the propellers that this engine turns, or its share of it. */
    static void reaction(ShaftEngineBlockEntity engine, Vector3d out) {
        out.zero();
        EngineSim sim = engine.core().sim;
        double scale = Config.THRUST_SCALE.get() * Config.TORQUE.get();
        if (scale == 0 || sim.phase != EngineSim.Phase.RUNNING || sim.powerKw <= 0 || !engine.hasNetwork()) {
            return;
        }
        KineticNetwork network = engine.getOrCreateNetwork();
        double all = 0;
        for (Map.Entry<KineticBlockEntity, Float> member : network.members.entrySet()) {
            KineticBlockEntity be = member.getKey();
            double rpm = be.getTheoreticalSpeed(), kw = member.getValue() * Math.abs(rpm) / Config.SU_PER_KW.get();
            all += kw;
            if (be instanceof BlockEntityPropeller && rpm != 0 && be.getBlockState().getBlock() instanceof IRotate shaft) {
                Vec3i axis = Direction.get(Direction.AxisDirection.POSITIVE, shaft.getRotationAxis(be.getBlockState())).getNormal();
                double torque = kw / (Math.abs(rpm) * REAL_SPEED * Math.PI / 30) * -Math.signum(rpm);
                out.add(axis.getX() * torque, axis.getY() * torque, axis.getZ() * torque);
            }
        }
        out.mul(all > 0 ? Math.min(1, sim.powerKw / all) * scale : 0);
    }

    static void apply(ServerSubLevel craft, Vector3d torque, double timeStep) {
        if (torque.lengthSquared() > 0) {
            craft.getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get()).getForceTotal().applyAngularImpulse(new Vector3d(torque).mul(timeStep));
        }
    }

    /** The rotors of each craft: they all act on the same body, so none can be worked out alone. */
    private static final Map<ServerSubLevel, Map<Rotor, Long>> ROTORS = new WeakHashMap<>();

    /** Angular momentum of all the engines on this craft, in its own axes. */
    private static Vector3d allOn(ServerSubLevel craft, Rotor one) {
        long now = craft.getLevel().getGameTime();
        Map<Rotor, Long> rotors = ROTORS.computeIfAbsent(craft, c -> new HashMap<>());
        rotors.put(one, now);
        rotors.values().removeIf(seen -> seen < now - 1 || seen > now); // taken off, or off the craft
        Vector3d all = new Vector3d();
        rotors.keySet().forEach(rotor -> all.add(rotor.spin));
        return all;
    }

    /** What spins in one engine. */
    static final class Rotor {
        /** Its angular momentum, in the craft's axes. */
        private final Vector3d spin = new Vector3d();
        private boolean known;

        /** @param turns which way it turns: 1 clockwise, seen from behind the engine; 0 when it stands */
        void apply(ServerSubLevel craft, RigidBodyHandle body, EngineCore core, Direction facing, double turns, double timeStep) {
            double momentum = core.spec.inertia * core.sim.speed * core.spec.realRpm * Math.PI / 30 / 1000 * Config.THRUST_SCALE.get() * Config.GYRO.get() * turns;
            Vec3i forward = facing.getNormal();
            Vector3d next = new Vector3d(forward.getX(), forward.getY(), forward.getZ()).mul(momentum);
            if (momentum == 0 && spin.lengthSquared() == 0) {
                known = true;
                return;
            }
            // a fast start twists the craft the other way
            Vector3d impulse = known ? spin.sub(next, new Vector3d()) : new Vector3d();
            spin.set(next);
            known = true;
            Vector3d turning = craft.logicalPose().transformNormalInverse(body.getAngularVelocity(new Vector3d()));
            Vector3d halfway = Gyroscope.halfway(craft.getMassTracker().getInverseInertiaTensor(), allOn(craft, this), turning, timeStep);
            impulse.add(Gyroscope.impulse(spin, halfway, timeStep));
            craft.getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get()).getForceTotal().applyAngularImpulse(impulse);
        }
    }
}
