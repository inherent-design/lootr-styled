package design.inherent.lootr_styled.resources;

import design.inherent.lootr_styled.ResourceId;
import java.awt.image.BufferedImage;

/** Authored trim lighting ranks and UV positions, not copies of upstream texture pixels. */
final class NativeTrimLighting {
  private NativeTrimLighting() {}

  record Plan(String digest, int width, int[] colors, String ranks) {
    void apply(BufferedImage image) {
      for (int i = 0; i < ranks.length(); i += 4) {
        int at = Integer.parseInt(ranks.substring(i, i + 3), 16);
        image.setRGB(at % width, at / width, colors[Character.digit(ranks.charAt(i + 3), 16)]);
      }
    }

    boolean trim(int x, int y) {
      int at = y * width + x;
      for (int i = 0; i < ranks.length(); i += 4)
        if (Integer.parseInt(ranks.substring(i, i + 3), 16) == at) return true;
      return false;
    }
  }

  static Plan plan(ResourceId target) {
    String key =
        switch (target.path()) {
          case "textures/shulker.png", "textures/entity/shulker_box/normal.png" -> "shulker";
          case "textures/shulker_opened.png", "textures/entity/shulker_box/normal_opened.png" ->
              "shulker_opened";
          case "textures/entity/loot_pot.png", "textures/entity/pot/normal.png" -> "loot_pot";
          case "textures/entity/loot_pot_open.png", "textures/entity/pot/normal_opened.png" ->
              "loot_pot_open";
          default -> "";
        };
    return switch (key) {
      case "shulker" ->
          new Plan(
              "4020b1eec3b7e3e36988d056077daf80e47cd1ea07292976a95cdffe4ef0be0b",
              64,
              new int[] {0xffb26411, 0xffdc9613, 0xffe9b115, 0xfffad64a, 0xfffdf55f},
              "023002c00e000ef01d731d8321732183320032f03e303ec05c825c925ca25cb25cc25d825d925da25db25dc35e825e92"
                  + "5ea25eb25ec35f825f925fa25fb25fc260c261c262c263c264c265c266c267c2683268c2693369c26a336ac26b326bc2"
                  + "6c016c116c216c306cc06cd26ce26cf26d026d126d226d306dc06dd36de36df46e046e136e236e306ec06ed26ee26ef2"
                  + "6f026f126f226f306fc06fd16fe16ff171427152716271727182719271a271b2810281f3850285f3890289f38d028df3"
                  + "910291f3950295f3990299f39d029df3ad43ad53ad63ad73ad83ad93ada3adb3b042b052b062b072b082b092b0a2b0b2"
                  + "b143b152b162b172b182b192b1a2b1b3b243b252b262b272b282b292b2a2b2b3b342b352b362b372b382b392b3a2b3b2"
                  + "b442b4b2b542b5b2b642b6b2b742b7b2b842b8b2b942b9b2ba42bab2bb42bbb2bc42bcb2bd42bdb2be42beb2bf42bfb2"
                  + "c001c011c021c032c040c0b0c0c2c0d2c0e2c0f2c102c112c122c132c140c1b0c1c2c1d2c1e3c1f4c204c213c222c232"
                  + "c240c2b0c2c2c2d2c2e2c2f2c302c312c322c332c340c3b0c3c2c3d1c3e1c3f1");
      case "shulker_opened" ->
          new Plan(
              "22d8c35cc2c35d66186025f60877dd6b66a6f12087631103a29cdf836785fef0",
              64,
              new int[] {0xff6b6356, 0xff7e7868, 0xff8e8a7b, 0xffb0afa0},
              "023002c00e000ef01d721d8221722182320032f03e303ec05c815c915ca15cb15cc15d815d915da15db15dc25e815e91"
                  + "5ea15eb15ec25f815f915fa15fb15fc160c161c162c163c164c165c166c167c1683168c1693269c16a326ac16b316bc1"
                  + "6c016c116c216c306cc06cd16ce16cf16d016d116d216d306dc06dd26de36df36e036e136e226e306ec06ed16ee16ef1"
                  + "6f016f116f216f306fc06fd16fe16ff171417151716171717181719171a171b1810181f2850185f2890189f28d018df2"
                  + "910191f2950195f2990199f29d019df2ad42ad52ad62ad72ad82ad92ada2adb2b041b051b061b071b081b091b0a1b0b1"
                  + "b142b151b161b171b181b191b1a1b1b2b242b251b261b271b281b291b2a1b2b2b341b351b361b371b381b391b3a1b3b1"
                  + "b441b4b1b541b5b1b641b6b1b741b7b1b841b8b1b941b9b1ba41bab1bb41bbb1bc41bcb1bd41bdb1be41beb1bf41bfb1"
                  + "c001c011c021c031c040c0b0c0c1c0d1c0e1c0f1c101c111c121c131c140c1b0c1c1c1d2c1e3c1f3c203c213c222c231"
                  + "c240c2b0c2c1c2d1c2e1c2f1c301c311c321c331c340c3b0c3c1c3d1c3e1c3f1");
      case "loot_pot" ->
          new Plan(
              "2058ac215fe1865270f5bd75ff6581ecfe9a5c34cd15e324d716148b7a7701b5",
              32,
              new int[] {0xffb26411, 0xffdc9613, 0xffe9b115, 0xfffad64a, 0xfffdf55f},
              "0082009200a200b200c200d200e200f20282029202a202b202c202d202e202f20482049204e204f20682069206e306f3"
                  + "0882089208e308f30a820a920ae10af10c820c920ca20cb30cc10cd10ce20cf20e820e920ea30eb30ec10ed10ee20ef2"
                  + "100210121022103210421052106210721082109210a310b310c110d110e210f211021112112311331142115211621172"
                  + "1182119211a211b211c211d211e211f2120012101220123012401250126112711281129112a212b212c012d012e012f0"
                  + "130013101320133013401350136013701380139013a013b013c013d013e013f0");
      case "loot_pot_open" ->
          new Plan(
              "c5668d12c30c2b89e4a923fd380c3799fd6f88992fca683d270b48538e3e51ad",
              64,
              new int[] {0xff6b6356, 0xff7e7868, 0xff8e8a7b, 0xffb0afa0},
              "0081009200a200b200c200d200e100f10481049204a204b204c204d204e204f20881089208e208f20c810c920ce20cf2"
                  + "1082109210e210f21482149214e114f11882189218a218b218c118d118e118f11c821c921ca21cb21cc11cd11ce21cf2"
                  + "200120112021203120412051206120712082209220a220b220c120d120e220f221022111212221322142215221622171"
                  + "2181219121a121b121c121d121e121f1240024102420243024402450246124712481249124a124b124c024d024e024f0"
                  + "250025102520253025402550256025702580259025a025b025c025d025e025f0");
      default -> null;
    };
  }
}
