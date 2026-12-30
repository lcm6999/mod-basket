package fr.bball;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class BallonEntity extends ThrowableItemProjectile {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> PRECISION =
            net.minecraft.network.syncher.SynchedEntityData.defineId(BallonEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);
    private Vec3 depart;
    java.util.UUID cible;  // destinataire d'une passe

    public BallonEntity(EntityType<? extends BallonEntity> type, Level level) { super(type, level); }
    public BallonEntity(EntityType<? extends BallonEntity> type, LivingEntity owner, Level level) {
        super(type, owner, level);
        depart = owner.position();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PRECISION, 0);
    }

    void setPrecision(int niveau) { entityData.set(PRECISION, niveau); }

    /** Rayon dans lequel le ballon rentre : s'agrandit avec la précision. */
    private double rayon() { return 0.55 + 0.035 * entityData.get(PRECISION); }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    @Override protected Item getDefaultItem() { return Basket.BALLON.get(); }
    @Override protected float getGravity() { return 0.05f; }

    @Override
    public void tick() {
        Vec3 avant = position();
        super.tick();
        if (isRemoved()) return;
        if (!level().isClientSide && isNoGravity() && tickCount > 30) setNoGravity(false);
        if (!level().isClientSide && contact(avant)) return;
        if (physiquePanier(avant)) return;
        if (level().isClientSide) return;
        Vec3 apres = position();
        for (int y = (int) Math.floor(apres.y) - 1; y <= (int) Math.floor(avant.y); y++) {
            double cercle = y + 0.52;
            if (avant.y > cercle && apres.y <= cercle) {
                Vec3 p = avant.lerp(apres, (avant.y - cercle) / (avant.y - apres.y));
                BlockPos milieu = BlockPos.containing(p.x, y + 0.5, p.z);
                // le cercle dépasse du bloc : on regarde aussi les blocs voisins
                for (BlockPos pos : BlockPos.betweenClosed(milieu.offset(-1, 0, -1), milieu.offset(1, 0, 1))) {
                    Block bloc = level().getBlockState(pos).getBlock();
                    if (bloc != Basket.PANIER_ROUGE.get() && bloc != Basket.PANIER_BLEU.get()) continue;
                    Direction face = level().getBlockState(pos).getValue(PanierBlock.FACING);
                    double cx = pos.getX() + 0.5 + face.getStepX() * 0.344;
                    double cz = pos.getZ() + 0.5 + face.getStepZ() * 0.344;
                    if (Math.hypot(p.x - cx, p.z - cz) > rayon()) continue;
                    panier(bloc == Basket.PANIER_ROUGE.get() ? "bleu" : "rouge", pos.immutable());
                    return;
                }
            }
        }
        if (tickCount > 200) tomber();
    }

    /** Rebond sur la planche et sur le cercle. Vrai si le ballon a rebondi. */
    private boolean physiquePanier(Vec3 avant) {
        Vec3 apres = position();
        BlockPos milieu = BlockPos.containing(apres);
        for (BlockPos pos : BlockPos.betweenClosed(milieu.offset(-2, -2, -2), milieu.offset(2, 1, 2))) {
            var etat = level().getBlockState(pos);
            if (!(etat.getBlock() instanceof PanierBlock)) continue;
            Direction face = etat.getValue(PanierBlock.FACING);
            Vec3 v = getDeltaMovement();
            // planche : la forme du bloc, grossie du rayon du ballon (position = bas du ballon)
            var planche = etat.getShape(level(), pos).bounds().move(pos).inflate(0.2);
            Vec3 centre = new Vec3(0, 0.25, 0);
            var choc = planche.clip(avant.add(centre), apres.add(centre));
            if (choc.isPresent()) {
                boolean axeX = face.getAxis() == Direction.Axis.X;
                double vers = axeX ? v.x * face.getStepX() : v.z * face.getStepZ();
                if (vers < 0) {  // le ballon arrive par devant
                    setPos(choc.get().subtract(centre).add(face.getStepX() * 0.05, 0, face.getStepZ() * 0.05));
                    rebond(axeX ? -v.x * 0.6 : v.x * 0.85, v.y * 0.85, axeX ? v.z * 0.85 : -v.z * 0.6);
                    return true;
                }
            }
            // cercle : un anneau autour du trou
            double cercle = pos.getY() + 0.52;
            if (avant.y > cercle && apres.y <= cercle) {
                Vec3 p = avant.lerp(apres, (avant.y - cercle) / (avant.y - apres.y));
                double cx = pos.getX() + 0.5 + face.getStepX() * 0.344;
                double cz = pos.getZ() + 0.5 + face.getStepZ() * 0.344;
                double d = Math.hypot(p.x - cx, p.z - cz);
                if (d > rayon() && d < rayon() + 0.33) {
                    double sens = d < rayon() + 0.15 ? -1 : 1;  // bord intérieur : revient vers le trou
                    double nx = (p.x - cx) / d * sens, nz = (p.z - cz) / d * sens;
                    setPos(p.x, cercle + 0.05, p.z);
                    rebond(v.x * 0.4 + nx * 0.12, Math.abs(v.y) * 0.5 + 0.05, v.z * 0.4 + nz * 0.12);
                    if (!level().isClientSide) { PanierBlock.secouer(level(), pos.immutable(), 3); Match.chronoAZero(); }
                    return true;
                }
            }
        }
        return false;
    }

    private void rebond(double x, double y, double z) {
        setDeltaMovement(x, y, z);
        hasImpulse = true;
        hurtMarked = true;
        if (!level().isClientSide)
            level().playSound(null, blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.25f, 1.8f);
    }

    static void dunk(net.minecraft.server.level.ServerPlayer auteur, BlockPos pos, Vec3 cercle, String equipe) {
        Level level = auteur.level();
        BallonEntity b = new BallonEntity(Basket.BALLON_LANCE.get(), level);
        b.setPos(cercle.x, cercle.y - 0.6, cercle.z);
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5f, 1.4f);
        b.setOwner(auteur);
        b.estDunk = true;
        b.panier(equipe, pos);
    }

    private boolean estDunk;

    private void panier(String equipe, BlockPos pos) {
        MinecraftServer s = level().getServer();
        boolean axeX = level().getBlockState(pos).getValue(PanierBlock.FACING).getAxis() == net.minecraft.core.Direction.Axis.X;
        double dx = depart == null ? 0 : depart.x - pos.getX() - 0.5;
        double dz = depart == null ? 0 : depart.z - pos.getZ() - 0.5;
        int mode = Math.max(0, Math.min(3, (int) Math.round((pos.getX() - 20000) / 200.0)));
        int demiLarg = new Stade(mode, 0).demiLarg;
        int pts = Math.hypot(dx, dz) > 12.5 || Math.abs(axeX ? dz : dx) > Math.min(12, demiLarg - 2) + 0.5 ? 3 : 2;
        PanierBlock.secouer(level(), pos, 1);
        Match.chronoAZero();
        level().playSound(null, pos, net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
                new net.minecraft.resources.ResourceLocation("bball", "panier")), SoundSource.BLOCKS, 2f, 1f);
        if (getOwner() instanceof net.minecraft.server.level.ServerPlayer p && Match.enJeu(p)) {
            Stats.ajouter(p, Stats.PANIERS, 1);
            Stats.ajouter(p, Stats.POINTS, pts);
            if (estDunk) Stats.ajouter(p, Stats.DUNKS, 1);
        }
        ItemEntity item = tomber();
        Runnable marquer = () -> {
            Match.panierEntrainement(pts);
            var src = s.createCommandSourceStack().withSuppressedOutput();
            s.getCommands().performPrefixedCommand(src, "scoreboard players set #pts bb " + pts);
            s.getCommands().performPrefixedCommand(src, "execute if score #jeu bb matches 1 run function bball:marque_" + equipe);
        };
        if (estDunk) {  // on attend la fin de l'animation avant la remise en jeu
            item.setPickUpDelay(40);
            Dunk.apres(marquer);
        } else marquer.run();
    }

    private ItemEntity tomber() {
        ItemEntity item = new ItemEntity(level(), getX(), getY(), getZ(), new ItemStack(Basket.BALLON.get()));
        item.setPickUpDelay(0);
        level().addFreshEntity(item);
        discard();
        return item;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        setNoGravity(false);
        Vec3 v = getDeltaMovement();
        Direction.Axis axe = hit.getDirection().getAxis();
        setDeltaMovement(
                axe == Direction.Axis.X ? -v.x * 0.6 : v.x * 0.8,
                axe == Direction.Axis.Y ? -v.y * 0.65 : v.y * 0.8,
                axe == Direction.Axis.Z ? -v.z * 0.6 : v.z * 0.8);
        if (!level().isClientSide) {
            level().playSound(null, blockPosition(), SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 1f, 0.8f);
            if (hit.getDirection() == Direction.UP && Math.abs(v.y) < 0.25) tomber();
        }
    }

    /** Les joueurs sont gérés par contact() : le ballon ne les traite pas comme un obstacle. */
    @Override
    protected boolean canHitEntity(net.minecraft.world.entity.Entity e) {
        return !(e instanceof Player) && super.canHitEntity(e);
    }

    private int apresContre;

    /** Contre si le joueur saute sur un ballon qui monte, sinon il l'attrape. Vrai si touché. */
    private boolean contact(Vec3 avant) {
        if (apresContre > 0) { apresContre--; return false; }
        Vec3 milieu = new Vec3(0, 0.25, 0);
        Vec3 a = avant.add(milieu), b = position().add(milieu);
        for (Player j : level().players()) {
            if (j.isSpectator() || (j == getOwner() && tickCount < 10)) continue;
            boolean saute = !j.onGround();
            boolean contre = saute && Contre.brasLeves(j) && j != getOwner() && !j.getUUID().equals(cible)
                    && !(getOwner() != null && j.getTeam() != null && j.getTeam() == getOwner().getTeam());
            // en sautant, les bras montent plus haut
            // un ballon qui retombe s'attrape de plus loin
            boolean retombe = getDeltaMovement().y < 0;
            double portee = contre ? 1.1 : retombe ? 0.9 : saute ? 0.6 : 0.4;
            float taille = Taille.facteur(j);  // plus grand : on attrape et on contre de plus loin
            portee *= taille * taille;
            var zone = j.getBoundingBox().inflate(portee, 0.3, portee)
                    .expandTowards(0, (contre ? 1.4 : retombe || saute ? 0.8 : 0.2) * taille, 0);
            if (!zone.contains(a) && !zone.contains(b) && zone.clip(a, b).isEmpty()) continue;
            Vec3 v = getDeltaMovement();
            if (contre) {
                apresContre = 10;
                rebond(-v.x * 0.4, -0.2, -v.z * 0.4);
                j.displayClientMessage(net.minecraft.network.chat.Component.literal("CONTRE !"), true);
                return true;
            }
            // un tir qui monte ne s'attrape pas en sautant : il faut lever les bras (A)
            if (saute && v.y > 0 && j != getOwner() && !j.getUUID().equals(cible)) continue;
            if (j.getInventory().contains(new ItemStack(Basket.BALLON.get())) || !j.getInventory().getItem(0).isEmpty()) continue;
            j.getInventory().setItem(0, new ItemStack(Basket.BALLON.get()));
            j.getInventory().selected = 0;
            level().playSound(null, j.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1f, 1f);
            discard();
            return true;
        }
        return false;
    }
}
